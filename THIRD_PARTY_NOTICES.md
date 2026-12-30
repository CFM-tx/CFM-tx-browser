# 第三方开源组件声明（THIRD_PARTY_NOTICES）

> 本文件随 HiMi 浏览器源码与安装包一并提供。应用内「关于 → 开源许可」可查看摘要。
> 最近更新：v1.8.0-pre（versionCode 20）。

## 1. 本应用自身

HiMi 浏览器（CFM-tx/CFM-tx-browser）为个人自用项目，仓库未附带开源许可证，**未向公众授予开源许可**。如后续改为开源发布，将在此补充对应许可证全文。

本版本（v1.8.0-pre）的 GeckoView 迁移准备工作中，**未复制或移植 AxTVBrowser、TV Bro 或任何 GPL/AGPL 代码**。若后续引入上述或其他 copyleft 代码，将在本文件逐项记录：版权人、许可证、来源仓库/版本、修改内容与修改日期，并在应用内许可页同步展示。

## 2. 实际打包的第三方组件

下列组件均通过 Maven 依赖引入，许可证均为 **Apache License 2.0**。版权归各组件原作者所有；本项目未修改其源码。

| 组件 | 版本 | 许可证 | 来源 |
| --- | --- | --- | --- |
| AndroidX Core KTX | 1.13.1 | Apache-2.0 | https://developer.android.com/jetpack/androidx/releases/core |
| AndroidX Lifecycle（runtime / runtime-compose） | 2.8.6 | Apache-2.0 | https://developer.android.com/jetpack/androidx/releases/lifecycle |
| AndroidX Activity Compose | 1.9.2 | Apache-2.0 | https://developer.android.com/jetpack/androidx/releases/activity |
| AndroidX Browser（Custom Tabs） | 1.8.0 | Apache-2.0 | https://developer.android.com/jetpack/androidx/releases/browser |
| AndroidX WebKit | 1.12.1 | Apache-2.0 | https://developer.android.com/jetpack/androidx/releases/webkit |
| AndroidX Media3（ExoPlayer / UI / HLS） | 1.4.1 | Apache-2.0 | https://developer.android.com/media/media3 |
| Jetpack Compose BOM（ui / material3 / material-icons-extended） | 2024.09.03 | Apache-2.0 | https://developer.android.com/jetpack/compose |
| OkHttp | 4.12.0 | Apache-2.0 | https://github.com/square/okhttp |
| Kotlinx Coroutines（Android） | 1.8.1 | Apache-2.0 | https://github.com/Kotlin/kotlinx.coroutines |
| Kotlin 标准库 | 2.0.20 | Apache-2.0 | https://github.com/JetBrains/kotlin |

> 构建工具 Android Gradle Plugin 8.5.2、Gradle 8.9、JDK 17 仅用于编译，不随 APK 分发。

## 3. 调研但本版未打包的组件

| 组件 | 调研版本 | 许可证 | 说明 |
| --- | --- | --- | --- |
| Mozilla GeckoView | 162.0.20261218144139（稳定版，2026-12 构建） | MPL-2.0 | 仅完成 AAR 下载、体积/ABI/minSdk 评估与 API 盘点，**未加入依赖、未打进本版 APK**。正式引入时需在此补充完整版权与 MPL-2.0 声明、来源与版本，并按 MPL 要求保留源码可得性说明。 |

GeckoView 官方仓库：https://github.com/mozilla-mobile/firefox-android ；许可证：https://www.mozilla.org/MPL/2.0/ 。

## 4. Apache License 2.0 摘要

版权所有（各组件原作者）。

依据 Apache License 2.0 授予使用、复制、修改、合并、发布、分发、再许可和销售本软件副本的权利，前提是：保留版权与许可声明、注明修改、并随附许可证副本。完整许可证文本见 https://www.apache.org/licenses/LICENSE-2.0 。

本项目对上述依赖的使用遵循其各自许可证；如发现遗漏或声明有误，请以对应上游组件的 LICENSE 文件为准并反馈修正。
