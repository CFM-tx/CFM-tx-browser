#!/usr/bin/env bash
# 出一版：编译 → 核对 → 生成 release/latest.json → 提交并推到 Git（通道一）
# 用法：tools/release.sh 1.6.0 8 "一句话说明"
set -euo pipefail

VER="${1:?用法: tools/release.sh <versionName> <versionCode> [说明]}"
CODE="${2:?缺 versionCode}"
NOTES="${3:-}"

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
REPO_SLUG="CFM-tx/CFM-tx-browser"
BRANCH="main"
RAW="https://raw.githubusercontent.com/${REPO_SLUG}/${BRANCH}/release"

# 1) 版本号写进 gradle
python3 - "$VER" "$CODE" <<'PY'
import re, sys
ver, code = sys.argv[1], sys.argv[2]
p = 'app/build.gradle.kts'
s = open(p).read()
s = re.sub(r'versionCode\s*=\s*\d+', f'versionCode = {code}', s)
s = re.sub(r'versionName\s*=\s*"[^"]*"', f'versionName = "{ver}"', s)
open(p, 'w').write(s)
PY

# 1.5) 门禁：断言清单（bash 版 + 按函数切片的 python 版）都过才发版
bash tools/preflight.sh || { echo "门禁没过（preflight.sh），停在这里不发版"; exit 1; }
python3 tools/preflight.py || { echo "门禁没过（preflight.py），停在这里不发版"; exit 1; }

# 2) 编译
env -u HTTP_PROXY -u HTTPS_PROXY -u http_proxy -u https_proxy \
  JAVA_HOME=/home/user/jdk17 /home/user/gradle-8.9/bin/gradle assembleRelease --no-daemon -g /tmp/gh \
  --project-cache-dir /tmp/bpc \
  -Dorg.gradle.jvmargs="-Xmx1500m -XX:MaxMetaspaceSize=384m -Djavax.net.ssl.trustStore=/home/user/tools/truststore.jks -Djavax.net.ssl.trustStorePassword=changeit" \
  -Porg.gradle.parallel=false -Dorg.gradle.vfs.watch=false -Dkotlin.compiler.execution.strategy=daemon -Dkotlin.daemon.jvm.options="-Xmx600m"

# 3) 核对版本与签名
APK_IN="app/build/outputs/apk/release/app-release.apk"
BT=/home/user/android-sdk/build-tools/35.0.0
$BT/aapt2 dump badging "$APK_IN" > /tmp/badging.txt 2>/dev/null
head -1 /tmp/badging.txt
$BT/apksigner verify --print-certs "$APK_IN" > /tmp/certs.txt
grep -i 'sha-256 digest' /tmp/certs.txt

# 4) 落到 release/ 并写 Git 侧清单（apkUrl 用 raw 绝对地址）
mkdir -p release
APK="release/HIMI-Browser-${VER}.apk"
cp "$APK_IN" "$APK"
SIZE=$(stat -c%s "$APK")
SHA=$(sha256sum "$APK" | cut -d' ' -f1)
python3 - "$VER" "$CODE" "$SIZE" "$SHA" "$RAW" "$NOTES" <<'PY'
import json, os, sys
ver, code, size, sha, raw, notes = sys.argv[1:7]
p = 'release/latest.json'
old = {}
if os.path.exists(p):
    old = json.load(open(p))
hist = old.get('history', [])
if old.get('versionName'):
    hist = [{"versionName": old["versionName"], "versionCode": old["versionCode"],
             "notes": old.get("notes", "")}] + hist
doc = {"versionName": ver, "versionCode": int(code),
       "apkUrl": f"{raw}/HIMI-Browser-{ver}.apk",
       "size": int(size), "sha256": sha,
       "notes": notes,
       "changelog": old.get('changelog', []) if old.get('versionName') == ver else [],
       "history": hist[:6]}
open(p, 'w').write(json.dumps(doc, ensure_ascii=False, indent=2) + "\n")
print("GIT  latest.json ->", doc["apkUrl"])
PY

# 5) 推 Git
git add -A
git commit -m "release: HIMI Browser v${VER} (${CODE}) ${NOTES}" || echo "无改动可提交"
git tag -f "v${VER}"
git push origin "$BRANCH"
git push -f origin "v${VER}"

echo
echo "通道一（Git）已就绪：${RAW}/latest.json"
echo "通道二（局域网端口）在 NAS 上跑： tools/publish-lan.ps1 -Version ${VER}"
