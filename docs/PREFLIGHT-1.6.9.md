# PREFLIGHT 1.6.9（出包前逻辑复验）

- 版本：`versionName=1.6.9` / `versionCode=17`（本审计首版出包为 1.6.7/15，tag `v1.6.7`；沿革见第 6 节），包名 `com.cfm.tx.browser`
- APK：`release/HIMI-Browser-1.6.9.apk`
- 体积：14,269,631 B（13.61 MiB）
- sha256：`9e6bf6ba7d45abd6e48ae2ff466245e002dc3cdfc33e2be7bddeab036fb3e199`
- 证书 SHA-256：`bcc8bb1bde4e48f2f5d65241b54a59a093492460973c41fa5f14b0b7f24ecce6`（与 1.6.6 同一张，可覆盖升级）
- 签名方案：v2（minSdk 26 / targetSdk 35 / compileSdk 35）
- Git：commit `db61acc`，tag `v1.6.9`，已推 `main`

## 0. 编译门禁

```
env -u HTTP_PROXY -u HTTPS_PROXY JAVA_HOME=/home/user/jdk17 gradle assembleRelease \
  --no-daemon -g /tmp/gh --project-cache-dir /tmp/bpc \
  -Dorg.gradle.jvmargs="-Xmx1500m -XX:MaxMetaspaceSize=384m ..." \
  -Dkotlin.compiler.execution.strategy=daemon -Dkotlin.daemon.jvm.options=-Xmx600m
→ BUILD SUCCESSFUL in 1m 21s   rc=0
```

`compileReleaseKotlin` 在 `:app:compileReleaseKotlin` 里 rc=0，无 `e:` / `error:`，只剩 deprecation 警告。

## A. 审计 8 条 → 代码级断言（按函数切片，不做整文件搜索）

门禁脚本：`tools/preflight.py`（本人写，函数切片）与 `tools/preflight.sh`（grep 计数版），`tools/release.sh` 第 1.5 步两个都跑，任一 FAIL 就停。

```
========================================================================
A. 审计 8 条（按函数切片，不做整文件模糊匹配）
========================================================================
PASS  1 网页强制深色只认开关（applyDarkMode 直接取 forceDark.value，无 !C.light / 无 && 组合）
      命中 L188  val on = store.forceDark.value
PASS  1b createWebView 复用同一套深色设置
      命中 L246  setDarkMode(web, store.forceDark.value)
PASS  2 菜单只剩 6 行 MenuRow，5 行重复项已删（命中 6 行）
      命中 L185  MenuRow(Icons.Outlined.Home, "添加到主屏幕", enabled = hasPage) { actions.onAddShortcut() }
      命中 L186  MenuRow(Icons.Outlined.ContentCopy, "复制链接地址", enabled = hasPage) { actions.onCopyLink() }
      命中 L187  MenuRow(Icons.Outlined.Search, "在网页中查找", enabled = hasPage) { actions.onFind() }
      命中 L188  MenuRow(
      命中 L193  MenuRow(Icons.Outlined.Print, "打印", enabled = hasPage) { actions.onPrint() }
      命中 L194  MenuRow(Icons.Outlined.Bookmarks, "书签与历史记录") { actions.onLibrary() }
PASS  2b 6 行内容齐全：添加到主屏幕/复制链接地址/在网页中查找/播放视频/打印/书签与历史记录
PASS  2c 设置里深色开关只有一处（在「搜索与浏览·页面」）
      命中 L256  网页强制深色", "亮色网页按算法反色，跟界面明暗无关", checked = store.forceDark.value) {
PASS  3 showHome 语义拆开：0 处旧名，9 处 showCustomize
      命中 L130  showCustomize by remember { mutableStateOf(false) }
      命中 L265  showCustomize -> { showCustomize = false; return true }
      命中 L304  showCustomize && !showDev && !showAi && libraryTab < 0 &&
      命中 L509  showCustomize = true },
      命中 L966  showCustomize) {
      命中 L967  showCustomize = false })
      命中 L983  showCustomize = true
PASS  3b 自定义页由 showCustomize 单独驱动
      命中 L966  if (showCustomize) {
      命中 L967  HomeCustomizeScreen(onBack = { showCustomize = false })
PASS  3c closePages() 互斥 9 个整页状态
      命中 L177  showMenu = false
      命中 L178  showTabs = false
      命中 L179  showSettings = false
      命中 L180  showData = false
      命中 L181  showCustomize = false
      命中 L182  showDev = false
      命中 L183  showDownloads = false
      命中 L184  showAi = false
      命中 L185  libraryTab = -1
PASS  3d 所有整页入口都先 closePages()（15 处）
PASS  3e 返回链与 chrome 判定都改用 showCustomize
      命中 L265  showCustomize -> { showCustomize = false; return true }
      命中 L304  val chromeVisible = !webFull && !showSettings && !showData && !showCustomize && ...
PASS  3f 起始页判定把 about:blank 当空白（起始页才露得出来）
      命中 L65   val blank: Boolean get() = url.isBlank() || url == HOME_URL
      命中 L68   get() = title.takeIf { it.isNotBlank() && it != HOME_URL }
PASS  4 关桌面版回落到系统默认 UA
      命中 L151  val mobile = WebSettings.getDefaultUserAgent(ctx)
PASS  5 shouldInterceptRequest 里写状态改走 view.post
      命中 L313  if (isMediaUrl(u)) view.post { tab.addMedia(listOf(u)) }
PASS  6 先拿 transport 再建标签（取不到不留野标签）
      命中 L377  val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
      命中 L378  val newTab = newTab(null, activate = true)
PASS  7 清洗数据不建临时 WebView，历史清在真实实例上
      命中 L218  tab.web.clearHistory()
PASS  8 网页下载统一走 Dl.enqueueDownload
      命中 L400  val id = enqueueDownload(
PASS  8b enqueueDownload 收 UA / Content-Disposition，命名规则统一
      命中 L25   userAgent: String? = null,
      命中 L26   contentDisposition: String? = null,
========================================================================
B. 同类问题二次扫描
========================================================================
PASS  B1 功能开关里不再出现 `&& !C.light`（0 处）
PASS  B2 shouldInterceptRequest 里没有裸写 Compose 状态（0 处赋值全部在 post 内）
PASS  B2b WebView 回调与 JSBridge 都 post 回主线程
PASS  B3 只剩 createWebView 里一个长驻实例（Tabs.kt:227），没有用完不 destroy 的临时 WebView
PASS  B4 13 处 catch(e: Exception) 全部落日志（AiClient:66 / AiTaskRunner:56 / AiSettings:34,47,65 /
      Store:236 / UpdateSheet:120 / Updater:92 / Dl:45 / InlineVideo:95 / PageText:31,44 / Tabs:300）
========================================================================
C. P2 顺手项
========================================================================
PASS  P2 reload 去掉冗余分支（L141 if (tab.blank) return）
PASS  P2 closeTab 关当前标签先右后左（L114 tabs[index.coerceAtMost(tabs.size-1)].id）
PASS  P2 addMedia 按内容判变化（L58 if (next != media) media = next）
PASS  P2 normalizeInput 要求字母顶级域，1.5+2 走搜索（L434）
PASS  P2 clearHistorySince(≤0) 语义写明（L201 cutoff <= 0L -> emptyList()）
========================================================================
SUMMARY  PASS=28  FAIL=0
========================================================================
```

`tools/preflight.sh` 8 条同样全 PASS：

```
PASS  菜单里没有第二处设置入口   0
PASS  设置齿轮仍在菜单头部       1
PASS  菜单 6 行动作              6
PASS  书签与历史记录仍在         1
PASS  设置页无空 onClick 行      0
PASS  更新镜像与代理常量         2
PASS  镜像改道 apkUrl            1
PASS  菜单用液态玻璃             2
```

## 2. 包核对（apksigner / aapt2，对 release 里那份）

```
package: name='com.cfm.tx.browser' versionCode='17' versionName='1.6.9'
        compileSdkVersion='35' platformBuildVersionName='15'
minSdkVersion:'26'  targetSdkVersion:'35'
Signer #1 certificate SHA-256 digest: bcc8bb1bde4e48f2f5d65241b54a59a093492460973c41fa5f14b0b7f24ecce6
```

## 3. 双通道

| 通道 | 地址 | 状态 |
| --- | --- | --- |
| Git（raw） | `https://raw.githubusercontent.com/CFM-tx/CFM-tx-browser/main/release/latest.json` | 已推，`200` 实测可取 |
| 局域网 8099 | `http://192.168.1.213:8099/browser/latest.json` | 待 NAS 落盘（云主机侧 8099 返回 503 / 无路由，本环境无 NAS Windows 主机） |

局域网清单与 Git 清单同版本同 sha，只有 `apkUrl` 换成本机端口；已生成字节一致的
`latest-lan-browser-1.6.9.json`（除 `apkUrl` 一行），在 NAS 上把它和 APK 一起放进 `C:\himi-update\www\browser\`
即可，或直接跑 `tools/publish-lan.ps1 -Version 1.6.9`（会校验 sha 后重写 apkUrl）。

## 4. 装后四项验收

| # | 验收项 | 对应改动 |
| --- | --- | --- |
| 1 | 浅色主题下开「网页强制深色」，网页真的变暗 | `Tabs.kt:188 setDarkMode` 只看 `forceDark.value`，不再 `&& !C.light` |
| 2 | 菜单只剩 6 行，设置里深色开关只有一处 | `BrowseMenu.kt:185-194`，`SettingsScreen.kt:256` |
| 3 | 点「自定义新标签页」直接进自定义页，返回回起始页 | `BrowserScreen.kt:966-967`，`showCustomize` 独立状态 |
| 4 | 连开 20 个 target=_blank 再全关，不留空白野标签 | `Tabs.kt:377` 先判 transport 再 newTab |

## 5. 工作树说明（如实记录）

本次发布的工作树里还混有同一仓库另一条并行会话的在飞改动，已一并编译进包并通过门禁：
`ui/q/Q.kt`（设置行加 `static`）、`update/Updater.kt`（更新检查加 gh-proxy 加速 + fastly 镜像，命中镜像时
apkUrl 改道）、`SettingsScreen.kt`（删掉「无痕浏览说明」那行死入口，它原来点进去指向新标签页自定义页）、
`tools/preflight.sh`、`tools/release.sh`（加门禁 + 独立 project-cache-dir）。这些改动均通过编译与门禁，
与本审计清单不冲突；唯一冲突点是它删掉了菜单里「书签与历史记录」行，已按审计要求恢复（菜单 6 行）。

## 6. 版本沿革（并发冲突，如实记录）

| 版本 | code | 内容 | 谁发的 |
| --- | --- | --- | --- |
| 1.6.7 | 15 | 审计 8 + P1 5 + P2 全落地，菜单 6 行 | 本会话，commit `25c43d1`，tag `v1.6.7` |
| 1.6.8 | 16 | 同一仓库另一并行会话在 41 秒后发出，删掉菜单第 6 行「书签与历史记录」，并把门禁断言改成 5 行 | 并行会话，commit `ddf231d` |
| 1.6.9 | 17 | 恢复第 6 行、门禁回到审计口径（6 行）、其余沿用 1.6.8 的在飞改动 | 本会话，commit `db61acc`，tag `v1.6.9` |

为什么要重发一版：`latest.json` 只能指向最高 versionCode，1.6.8 已把 code 抬到 16，
回退成 15 会让装了 1.6.8 的用户收不到"更新"。所以按审计要求把第 6 行补回来、以 1.6.9/17 收口。
