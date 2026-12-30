# GeckoView 内核迁移方案与进度（HiMi 浏览器）

> 状态：**未完成内核替换**。本文是迁移准备阶段的设计与盘点，配套版本 `v1.8.0-pre`（versionCode 20）。
> 该版本仍使用系统 WebView，仅新增迁移说明、开源许可入口与本方案文档；**不得对外宣称已切换到 GeckoView**。

## 1. 结论与策略

- 现有浏览器约 8.6k 行、17 个文件直接引用 `android.webkit`，核心集中在 `web/Tabs.kt`（约 628 行）与 `BrowserScreen.kt`（约 1404 行）。`Tab` 直接持有真实 `WebView`，并把标题、URL、进度、前后退、错误、媒体嗅探、缩略图等状态暴露给 Compose。
- 直接全量替换会同时改动内核生命周期、JS 桥、下载、新窗口、长按菜单、UA、深色、缩放、Cookie/清数据、缩略图等多条链路，且当前无真机/模拟器可做运行验证，风险高。
- 因此采用**抽象内核 + 分阶段切换**：先定义 `BrowserEngine` 能力接口，保留 `WebViewEngine` 作为默认实现；GeckoView 作为新实现按里程碑接入，每阶段可编译、可回滚。
- 本阶段（M0）只做：依赖与体积评估、API 核对、许可与说明、迁移文档、设置页入口。不改变线上行为。

## 2. 现有调用面盘点（迁移影响范围）

| 能力 | 现有实现位置（摘要） | WebView 关键 API | GeckoView 对应方向 |
| --- | --- | --- | --- |
| 标签生命周期/预热/增删切 | `web/Tabs.kt` `TabsController`、`Tab` | `WebView` 构造、`loadUrl`、`onPause/onResume`、`destroy` | `GeckoSession` + `GeckoRuntime`（全局单例），`open(runtime)`/`close()`/`setActive` |
| 导航/前进后退/刷新/停止 | `Tab`、`BrowserScreen.kt` | `canGoBack/Forward`、`goBack/Forward`、`reload`、`stopLoading` | `GeckoSession.goBack/goForward/reload`；`NavigationDelegate.onCanGoBack/onCanGoForward` |
| 标题/URL/进度/加载状态 | `Tab` 状态 + 回调 | `onPageStarted/Finished`、`onProgressChanged`、`onReceivedTitle`、`onPageFinished` 取 URL | `ProgressDelegate.onPageStart/onPageStop/onProgressChange`、`NavigationDelegate.onLocationChange`、`ContentDelegate.onTitleChange` |
| 错误页/网络错误 | `BrowserScreen.kt`、`Tabs.kt` | `onReceivedError` | `NavigationDelegate.onLoadError`（注意错误码与子资源差异） |
| 新窗口/target=_blank | `Tabs.kt` `onCreateWindow` | `WebChromeClient.onCreateWindow` | `NavigationDelegate.onNewSession(LoadRequest, GeckoResult<GeckoSession>)`，需把新 session 挂到标签体系 |
| 长按/上下文菜单 | `Tabs.kt` | `setOnLongClickListener` + `WebView.HitTestResult` | `ContentDelegate.onContextMenu`（`ContextElement` 提供链接/图片信息） |
| 下载（统一入队） | `Tabs.kt` `setDownloadListener`、`enqueueDownload` | `DownloadListener.onDownloadStart` | 下载走 `WebExtension.DownloadDelegate`/`WebExtension.Download` 与 `ContentDelegate.onExternalResponse`；需重新实现 MIME、文件名、Cookie、断点与通知 |
| 视频/媒体嗅探与去重 | `Tabs.kt`、`BrowserScreen.kt` | `shouldInterceptRequest` 嗅探媒体、`MediaSession`/播放器联动 | `ContentDelegate` 资源拦截需用 `WebExtension`/请求拦截能力；媒体状态用 `MediaDelegate` |
| JS 桥（HimiNative） | `Tabs.kt` `addJavascriptInterface`、`BrowserScreen.kt` 调用 | `@JavascriptInterface`、`evaluateJavascript` | `WebExtension` + `MessageDelegate`（`onMessage`）；`GeckoSession.evaluateJS`（返回 `GeckoResult`）。需重写桥的注册、线程与回调模型 |
| AI SSE 流式 | 页面内 fetch/EventSource + 桥接 | 依赖 WebView 网络栈与 JS 回调 | 优先在页面内完成；若需原生代理，改用 OkHttp 直连，不依赖内核 |
| UA/桌面模式/缩放/强制深色 | `Tabs.kt`、设置项 | `settings.userAgentString`、`setUseWideViewPort`、`setLoadWithOverviewMode`、`setInitialScale`、`WebSettings` 深色 | `GeckoRuntimeSettings`/`GeckoSession` 相关设置、`GeckoRuntimeSettings.Builder`；深色需评估 `pref`/`ColorScheme`，不能直接照搬 `WebSettings.setForceDark` |
| Cookie/清数据/缓存 | `Tabs.kt`、设置页 | `CookieManager`、`clearCache`、`clearHistory` | `GeckoRuntime` 的 Cookie/存储管理与 `GeckoSession` 清理；需核对具体类与方法（以 AAR 为准） |
| 缩略图 | `Tabs.kt`/`BrowserScreen.kt` | `WebView` 截图/`onPageFinished` 取图 | `GeckoSession.captureScreenshot`（返回 `GeckoResult<Bitmap>`，以 AAR 为准） |
| 打印 | （如启用） | `WebView` 打印框架 | `GeckoViewPrintDocumentAdapter` + `GeckoView.setPrintDelegate` |
| 外部 scheme/跳转 | `Tabs.kt` `shouldOverrideUrlLoading` | `WebViewClient.shouldOverrideUrlLoading` | `NavigationDelegate.onLoadRequest`（返回 `Allow/Deny`）或 `GeckoRuntime` 的 app-link 处理 |

> 上表中 GeckoView 的方法名已对照当前 AAR（`geckoview.aar`，版本 162.0.20261218144139）的 `classes.jar` 核对；下载、Cookie、JS 消息、截图等个别入口在正式编码前仍需用 `javap`/官方文档再确认签名与线程模型。

## 3. 目标抽象（BrowserEngine）

建议在 `web/engine/` 下新增接口，把 `Tab` 中对 `WebView` 的直接持有改为对引擎的持有；Compose 层只依赖引擎暴露的状态流，不直接接触内核类。

```kotlin
interface BrowserEngine {
    val state: EngineState            // url/title/progress/canBack/canForward/loading/error
    fun attach(container: ViewGroup)  // 把内核视图挂到 Compose AndroidView
    fun load(url: String)
    fun reload()
    fun goBack(); fun goForward(); fun stop()
    fun setUserAgent(ua: String?)
    fun setDesktopMode(enabled: Boolean)
    fun setForceDark(enabled: Boolean)
    fun evaluateJs(script: String, onResult: (String?) -> Unit)
    fun destroy()
    // 事件回调：导航、标题、进度、错误、新窗口、上下文菜单、下载、媒体、JS 消息
    var listener: EngineListener?
}

interface EngineListener {
    fun onUrlChanged(url: String)
    fun onTitleChanged(title: String)
    fun onProgress(p: Int)
    fun onLoadingChanged(loading: Boolean)
    fun onError(url: String, code: Int, description: String?)
    fun onNewSession(request: LoadRequest, result: GeckoResult<GeckoSession>?) // 仅 GV
    fun onContextMenu(element: ContextElement)
    fun onDownload(info: DownloadInfo)
    fun onJsMessage(name: String, payload: String)
}
```

- `WebViewEngine`：把现有 `Tabs.kt`/`BrowserScreen.kt` 中已验证逻辑平移进实现，保证默认行为不变（本版仍走它）。
- `GeckoEngine`：M1 起实现，内部持有 `GeckoSession`，用各 Delegate 把事件翻译成 `EngineListener`。
- `EngineFactory`：按设置/构建开关选择实现；切换期保留 `WebViewEngine` 回滚路径。
- 状态用 `StateFlow`/`MutableStateFlow` 暴露，替代 `Tab` 内直接读写 WebView 的散点调用；`TabsController` 只管理标签集合与生命周期。

## 4. 分阶段里程碑

### M0 准备（本版 v1.8.0-pre / 20）
- [x] 盘点 WebView 调用面与功能清单。
- [x] 下载并评估 GeckoView AAR（体积、ABI、minSdk）。
- [x] 核对核心 Delegate/Result 类名。
- [x] 新增 `THIRD_PARTY_NOTICES.md` 与应用内开源许可/迁移说明入口。
- [x] 建立本迁移文档与回滚策略。
- [ ] 建立 `BrowserEngine` 接口与 `WebViewEngine` 平移（不改变行为）。

### M1 最小可用 GeckoView（arm64）
- [ ] 引入 GV 依赖（仅 arm64-v8a 或 ABI 分包），`GeckoRuntime` 单例初始化与生命周期。
- [ ] `GeckoEngine` 实现 load/reload/back/forward/stop、URL/标题/进度/加载状态、错误页。
- [ ] 标签创建/切换/关闭/预热与 `setActive` 正确联动；多标签内存与 `close()` 释放。
- [ ] 基础 UA、桌面模式、缩放、外部 scheme 拦截。
- [ ] 真机/模拟器验证：打开网页、前进后退、刷新、多标签、横竖屏、进程重建。

### M2 交互与桥接
- [ ] `onNewSession` 新窗口/`target=_blank` 接入标签体系。
- [ ] `onContextMenu` 长按菜单（链接/图片/复制/在新标签打开）。
- [ ] HimiNative JS 桥迁移到 `WebExtension.MessageDelegate`，保持现有方法名与返回格式，避免页面侧改动。
- [ ] 下载：`WebExtension.DownloadDelegate`/`onExternalResponse` 接入现有统一下载队列、通知、断点与目录选择。
- [ ] Cookie/缓存/清数据、缩略图、打印、权限请求（`PermissionDelegate`）、弹窗（`PromptDelegate`）。

### M3 媒体与 AI 等增强
- [ ] 视频嗅探/去重、全屏（`onFullScreen`）、媒体控制与现有播放器联动。
- [ ] AI SSE 流式在 GV 下的验证；必要时改为 OkHttp 原生通道。
- [ ] 强制深色/配色方案在 GV 下的等价实现与兼容性。
- [ ] 书签、历史、设置、更新器等与内核解耦部分回归。

### M4 体积、分发与发布
- [ ] ABI 分包或 App Bundle，控制单包体积；评估 x86_64 是否保留。
- [ ] 下载/内核资源的离线或按需加载方案。
- [ ] 崩溃上报、`onCrash` 恢复、`GeckoRuntime` 异常重启。
- [ ] 全量回归 + 版本说明（区分已验证/适配中），按既定发版流程出正式包。

## 5. 体积与分发约束（已实测）

- 调研 AAR：`.gv/geckoview.aar` 约 240MB（含全 ABI），`minSdk 26`。
- 仅 `arm64-v8a` 的 `libxul.so` 约 148.8MB；`x86_64` 约 161.5MB；全 ABI 更大。
- 现有 Git raw 通道对单文件有大小限制，全量 GV 不适合经 `raw.githubusercontent.com` 直接分发。可选：
  1. **ABI 分包**：arm64 与 x86_64 分开出 APK，`latest.json` 按 ABI 选择；
  2. **App Bundle / 动态特性模块**：按设备 ABI 下发；
  3. **Release 附件托管**：大体积内核或整包走 GitHub Release 资产/对象存储，更新器支持多资产；
  4. 评估按需下载内核（首启下载），但需处理完整性校验、离线与隐私。
- 本版 `.gv/` 已加入 `.gitignore`，避免把 240MB 调研产物提交进仓库。

## 6. 验证清单（当前无设备，需在 M1 起补齐）

- 编译：`JAVA_HOME=/home/user/jdk17`、`gradle assembleRelease`、`aapt2`/`apksigner` 核对。
- 真机/模拟器：启动、加载、前进后退、刷新、多标签切换与回收、横竖屏、进程被杀后恢复。
- 功能回归：下载（含断点/通知/目录）、长按菜单、新窗口、JS 桥、AI 流式、视频全屏与嗅探、书签/历史、清数据、UA/桌面/深色、外部链接。
- 稳定性：长时间多标签内存、`onCrash` 恢复、弱网/断网错误页、下载中断与重试。
- 合规：`THIRD_PARTY_NOTICES.md` 与应用内许可页版本一致；若引入 MPL 代码，保留版权、许可证、来源、修改说明并提供源码获取方式。

## 7. 风险与回滚

- **主要风险**：JS 桥与下载/媒体链路改动面大；GV 与 WebView 的 Cookie、弹窗、文件选择、全屏、深色行为存在差异；体积显著增加；无设备验证会放大回归风险。
- **回滚**：`BrowserEngine` 抽象 + 构建开关保留 `WebViewEngine`，M1–M3 任一阶段出现阻断问题可切回 WebView 出包；`main` 保持可编译，不在未验证时删除 WebView 实现。
- **禁止事项**：在未完成 M1 真机验证前，不在更新说明中宣称“已切换 GeckoView”；不把调研 AAR 或大体积二进制提交到 Git；不移植未保留许可与来源的第三方代码。
