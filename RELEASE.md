# 发布与更新：只认 Git

App 里的更新只做一件事——拿 `release/latest.json`、比 `versionCode`、下包、校验 `sha256` 后交系统安装器。
清单只放 Git 仓库（APK 与 latest.json 都在 `release/`），客户端里不显示任何接口地址，只有「版本检查更新」按钮。

## 出包

```bash
bash tools/release.sh 1.7.1 19 "一句话说明"
```

脚本按顺序做：写版本号 → `tools/preflight.sh` + `tools/preflight.py` 两道门禁（任一 FAIL 立即退出）→ `assembleRelease`
→ `aapt2 dump badging` 与 `apksigner verify --print-certs` 核对 → 拷 `release/HIMI-Browser-<ver>.apk` → 写 `release/latest.json`
→ `git commit` + `git tag -f v<ver>` + push。

## changelog

`release/latest.json` 的 `changelog` 需在脚本跑完后单独写（按 `[{title, items[]}]` 分组），再
`git commit && git tag -f vX.Y.Z && git push origin main vX.Y.Z`。

## 清单兜底

客户端依次读取 raw 直连与 jsDelivr 镜像的 `latest.json`，取更高的 `versionCode`；APK 地址仍使用清单中的 Git raw URL，下载时支持断点续传和 SHA-256 校验。

jsDelivr 可能缓存旧清单，因此只作为清单兜底，不用它覆盖更高版本。

## 每次发版必须同步 Git（硬性要求）

自 2.0.0 起 APK 约 204 MiB，超过 GitHub 单文件 100 MB 限制，**APK 不进 Git**，只走 NAS 静态直链；
但**清单必须每次同步**，不允许只更新 NAS 而漏掉 Git：

1. 出包并写入 NAS 清单：`/vol2/1001/飞牛分包/HIMI 浏览器/安装包/latest.json`（`apkUrl` 指向 `https://himi.fnos88.xyz/...`）。
2. 把同一份 `latest.json` 覆盖到本仓库 `release/latest.json`，`versionCode` 必须与 APK 实际值一致。
3. `git commit -m "release: 发布 X.Y.Z（一句话说明，versionCode N，走 NAS 分发直链）"`。
4. `git tag -f vX.Y.Z && git push origin main vX.Y.Z`。
5. 校验三源一致：raw 直连、jsDelivr、NAS 清单都应返回新 `versionCode`；jsDelivr 有缓存时执行
   `curl https://purge.jsdelivr.net/gh/CFM-tx/CFM-tx-browser@main/release/latest.json` 刷新。

客户端按 `versionCode` 取三源最高值，任一源滞后不影响升级，但 Git 清单滞后会导致纯 Git 通道用户收不到更新。
