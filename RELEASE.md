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
