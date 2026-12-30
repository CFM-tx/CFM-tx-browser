# 发布与更新：只认 Git（1.7.0 起）

> 1.7.0 起局域网源接口（192.168.1.213:8099）已废弃，`tools/publish-lan.ps1` 仅留档。以下只保留 Git 通道描述。

App 里的更新只做一件事——拉 `latest.json`、比 `versionCode`、下包、校验 `sha256` 后交系统安装器。
清单格式两条通道完全一致，区别只在谁托管：

| 通道 | 清单地址 | 什么时候走它 |
|---|---|---|
| 局域网端口 | `http://192.168.1.213:8099/browser/latest.json` | 在家、同网段，最快，不占公网 |
| Git 仓库 | `https://raw.githubusercontent.com/CFM-tx/CFM-tx-browser/main/release/latest.json` | 出门在外，公网可读 |

设置 → 更新 → 更新来源：`自动`（先局域网，不通再 Git）/ `局域网` / `Git`。
自动模式下，局域网已经拿到更高的版本就不再发公网那次请求；两条通道都拿到时取 `versionCode` 大的。

## 出一版（通道一：Git）

```bash
tools/release.sh 1.6.0 8 "一句话说明"
```

做四件事：改 `app/build.gradle.kts` 的版本号 → `assembleRelease` → `aapt2`/`apksigner` 核对 → 把 APK 放进 `release/`、写 `release/latest.json`（`apkUrl` 用 raw 绝对地址）→ commit + tag `v1.6.0` + push `main`。

仓库是公开的，所以 raw 能被匿名读，App 不需要任何 token 就能从 Git 更新。代价是每个版本的 APK（约 14 MB）会进仓库历史。

## 推到局域网端口（通道二，在 NAS 上跑）

```powershell
tools\publish-lan.ps1 -Version 1.6.0
```

取 Git 上那份清单 → 下 APK 到 `C:\himi-update\www\browser\` → 把 `apkUrl` 换成本机端口地址 → 落盘 `latest.json` → HEAD 实测一次。已经有同名 APK 时会跳过下载；也可以 `-ApkPath` 直接给包。

平时只要跑过 `release.sh`，NAS 上一条命令就让两条通道同版；先推 Git 再推端口，顺序不能反（端口脚本从 Git 取清单）。
