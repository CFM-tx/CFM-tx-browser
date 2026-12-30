#!/usr/bin/env python3
# 发包前逻辑核对：把审计里的条目写成按函数切片的断言，逐条打印命中行。
# 用法： python3 tools/preflight.py [--root .]
import argparse
import json
import os
import re
import sys

ROOT = "."
FAILS = []
PASSES = []


def add(ok, name, detail=""):
    (PASSES if ok else FAILS).append(name)
    print(("PASS  " if ok else "FAIL  ") + name + ("  " + detail if detail else ""))


def read(rel):
    p = os.path.join(ROOT, rel)
    with open(p, encoding="utf-8") as f:
        return f.read()


def lineof(text, idx):
    return text.count("\n", 0, idx) + 1


def slice_block(text, marker, occurrence=0):
    """从 marker 起找第一个 {，按花括号配对切出整块；返回 (slice_text, start_line)。"""
    idx = -1
    for _ in range(occurrence + 1):
        idx = text.find(marker, idx + 1)
        if idx < 0:
            raise SystemExit("找不到切片标记：%s" % marker)
    start = text.find("{", idx)
    if start < 0:
        raise SystemExit("切片没有块：%s" % marker)
    depth = 0
    for i in range(start, len(text)):
        if text[i] == "{":
            depth += 1
        elif text[i] == "}":
            depth -= 1
            if depth == 0:
                return text[idx:i + 1], lineof(text, idx)
    raise SystemExit("切片花括号不闭合：%s" % marker)


def hits(sl, base_line, pattern):
    """在切片里按正则找命中，返回 [(绝对行号, 行内容)]。"""
    out = []
    for n, ln in enumerate(sl.split("\n")):
        if re.search(pattern, ln):
            out.append((base_line + n, ln.strip()))
    return out


def show(rows, prefix="      命中"):
    for ln, txt in rows:
        print("%s L%-4d %s" % (prefix, ln, txt))


def must(ok, name, rows=None, extra=""):
    add(ok, name, extra)
    if rows:
        show(rows)


def main():
    global ROOT
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=".")
    ROOT = ap.parse_args().root

    tabs = read("app/src/main/java/com/cfm/tx/browser/web/Tabs.kt")
    menu = read("app/src/main/java/com/cfm/tx/browser/ui/BrowseMenu.kt")
    browser = read("app/src/main/java/com/cfm/tx/browser/ui/BrowserScreen.kt")
    settings = read("app/src/main/java/com/cfm/tx/browser/ui/SettingsScreen.kt")
    dl = read("app/src/main/java/com/cfm/tx/browser/web/Dl.kt")
    store = read("app/src/main/java/com/cfm/tx/browser/data/Store.kt")

    print("=" * 72)
    print("A. 审计 8 条（按函数切片，不做整文件模糊匹配）")
    print("=" * 72)

    # ---- 1 深色开关只看开关自身 ----
    sl, base = slice_block(tabs, "private fun setDarkMode(")
    r2 = hits(sl, base, r"!C\.light|store\.forceDark")  # 开关值由调用方传入，函数里不该再判断
    sl2, base2 = slice_block(tabs, "fun applyDarkMode(")
    r3 = hits(sl2, base2, r"val on = store\.forceDark\.value")
    r4 = hits(sl2, base2, r"!C\.light|&&")
    must(len(r3) == 1 and not r2 and not r4,
         "1 网页强制深色只认开关（applyDarkMode 直接取 forceDark.value，无 !C.light / 无 && 组合）",
         r2 + r3 + r4)

    # createWebView 也走 setDarkMode
    cw, cwb = slice_block(tabs, "private fun createWebView(")
    rc = hits(cw, cwb, r"setDarkMode\(web, store\.forceDark\.value\)")
    rcbad = hits(cw, cwb, r"WebSettingsCompat\.setAlgorithmicDarkeningAllowed\(this")
    must(len(rc) == 1 and not rcbad, "1b createWebView 复用同一套深色设置", rc + rcbad)

    # ---- 2 菜单去重 ----
    mb, mbb = slice_block(menu, "fun BrowseMenu(")
    gone = ["页面缩放", "桌面版网站", "网页强制深色", "自定义新标签页"]
    rows = []
    for g in gone:
        rows += hits(mb, mbb, re.escape(g))
    rowcount = hits(mb, mbb, r"^\s*MenuRow\(")
    must(not rows and len(rowcount) == 6,
         "2 菜单只剩 6 行 MenuRow，5 行重复项已删（命中 %d 行）" % len(rowcount),
         rows + rowcount)
    keep = ["添加到主屏幕", "复制链接地址", "在网页中查找", "播放视频", "打印", "书签与历史记录"]
    missing = [k for k in keep if k not in mb]
    must(not missing, "2b 6 行内容齐全：%s" % "/".join(keep), [])
    # 设置只许有头部齿轮一个入口；书签与历史记录这一行必须在（审计要求 6 行）
    dup = hits(mb, mbb, "书签与历史记录")
    gear = hits(mb, mbb, r"MenuCircle\(Icons\.Outlined\.Settings")
    setrow = hits(mb, mbb, r"MenuRow\(Icons\.Outlined\.Settings")
    must(len(dup) == 1 and len(gear) == 1 and not setrow,
         "2c 设置只有一个入口（0 处列表行）、书签行存在", dup + gear + setrow)

    dark_all = [(lineof(settings, m.start()), settings[m.start():settings.find("\n", m.start())].strip())
                for m in re.finditer("网页强制深色", settings)]
    sp_page, spb = slice_block(settings, "private fun SearchPage(")
    lp_page, lpb = slice_block(settings, "private fun LookPage(")
    must(len(dark_all) == 1 and "网页强制深色" in sp_page and "网页强制深色" not in lp_page,
         "2c 设置里深色开关只有一处（在「搜索与浏览·页面」）", dark_all)

    # ---- 3 自定义新标签页 ----
    zero = [(lineof(browser, m.start()), "showHome") for m in re.finditer(r"\bshowHome\b", browser)]
    cust = [(lineof(browser, m.start()), browser[m.start():browser.find("\n", m.start())].strip())
            for m in re.finditer(r"\bshowCustomize\b", browser)]
    must(not zero and len(cust) >= 5, "3 showHome 语义拆开：0 处旧名，%d 处 showCustomize" % len(cust),
         (zero + cust)[:12])

    open_cust = hits(browser, 1, r"if \(showCustomize\) \{|HomeCustomizeScreen\(onBack = \{ showCustomize = false \}\)")
    must(len(open_cust) == 2, "3b 自定义页由 showCustomize 单独驱动", open_cust)

    cp, cpb = slice_block(browser, "fun closePages()")
    need = ["showMenu", "showTabs", "showSettings", "showData", "showCustomize", "showDev"]
    miss = [n for n in need if n not in cp]
    must(not miss, "3c closePages() 互斥 6 个整页状态", hits(cp, cpb, r"= false") + hits(cp, cpb, r"libraryTab = -1"))

    calls = hits(browser, 1, r"closePages\(\)")
    must(len([c for c in calls if "closePages();" in c[1] or c[1].endswith("closePages()")]) >= 8,
         "3d 所有整页入口都先 closePages()（%d 处）" % len(calls), calls[:14])

    back = hits(browser, 1, r"showCustomize -> \{ showCustomize = false; return true \}")
    chrome = hits(browser, 1, r"val chromeVisible = .*!showCustomize")
    must(len(back) == 1 and len(chrome) == 1, "3e 返回链与 chrome 判定都改用 showCustomize", back + chrome)

    blank = slice_block(tabs, "val blank: Boolean")[0]
    must('url == HOME_URL' in blank and 'isBlank()' in blank,
         "3f 起始页判定把 about:blank 当空白（起始页才露得出来）",
         hits(blank, lineof(tabs, tabs.find("val blank: Boolean")), r"."))

    # ---- 4 UA 回落 ----
    ua, uab = slice_block(tabs, "fun applyUserAgent(")
    okua = hits(ua, uab, r"WebSettings\.getDefaultUserAgent\(ctx\)")
    badua = hits(ua, uab, r"else null")
    must(len(okua) == 1 and not badua, "4 关桌面版回落到系统默认 UA", okua + badua)

    # ---- 5 addMedia 回主线程 ----
    si, sib = slice_block(tabs, "override fun shouldInterceptRequest(")
    ok5 = hits(si, sib, r"view\.post \{ tab\.addMedia")
    bad5 = hits(si, sib, r"^\s*tab\.addMedia")
    must(len(ok5) == 1 and not bad5, "5 shouldInterceptRequest 里写状态改走 view.post", ok5 + bad5)

    # ---- 6 onCreateWindow 先判 transport ----
    oc, ocb = slice_block(tabs, "override fun onCreateWindow(")
    i_trans = oc.find("WebView.WebViewTransport ?: return false")
    i_new = oc.find("newTab(null")
    rows6 = hits(oc, ocb, r"WebViewTransport \?: return false|val newTab = newTab\(")
    must(0 <= i_trans < i_new, "6 先拿 transport 再建标签（取不到不留野标签）", rows6)

    # ---- 7 clearBrowsingData 不再建临时 WebView ----
    cc = slice_block(tabs, "fun clearCacheOnly(")[0]
    cb = slice_block(tabs, "fun clearBrowsingData(")[0]
    tmp = hits(cc, 1, r"WebView\(ctx\)") + hits(cb, 1, r"WebView\(ctx\)")
    hist = hits(cb, 1, r"tab\.web\.clearHistory\(\)")
    must(not tmp and len(hist) == 1, "7 清洗数据不建临时 WebView，历史清在真实实例上", tmp + hist)

    # ---- 8 下载收敛 ----
    dls, dlsb = slice_block(tabs, "private val downloadListener")
    ok8 = hits(dls, dlsb, r"enqueueDownload\(")
    bad8 = hits(dls, dlsb, r"DownloadManager\.Request|addRequestHeader")
    must(len(ok8) == 1 and not bad8, "8 网页下载统一走 Dl.enqueueDownload", ok8 + bad8)
    sig, sigb = slice_block(dl, "fun enqueueDownload(")
    rows8 = hits(sig, sigb, r"userAgent: String\? = null|contentDisposition: String\? = null")
    must(len(rows8) == 2 and "URLUtil.guessFileName(url, contentDisposition, mime)" in sig,
         "8b enqueueDownload 收 UA / Content-Disposition，命名规则统一", rows8)

    print()
    print("=" * 72)
    print("B. 同类问题二次扫描（c）")
    print("=" * 72)

    # B1 所有 && !C.light
    rows = []
    for dirpath, _, files in os.walk(os.path.join(ROOT, "app/src/main/java")):
        for f in files:
            if not f.endswith(".kt"):
                continue
            p = os.path.join(dirpath, f)
            rel = os.path.relpath(p, ROOT)
            with open(p, encoding="utf-8") as fh:
                txt = fh.read()
            for m in re.finditer(r"&&\s*!C\.light|!C\.light\s*&&", txt):
                rows.append("%s:%d  %s" % (rel, lineof(txt, m.start()),
                                           txt[txt.rfind("\n", 0, m.start()) + 1:txt.find("\n", m.start())].strip()))
    print("B1  `&& !C.light` 组合（只允许纯视觉配色，不允许门控功能）：%d 处" % len(rows))
    for r in rows:
        print("      " + r)
    add(not rows, "B1 功能开关里不再出现 `&& !C.light`（%d 处）" % len(rows))

    # B2 跨线程写 Compose state：只查确实跑在 WebView IO 线程里的那个回调
    si, sib = slice_block(tabs, "override fun shouldInterceptRequest(")
    risky = hits(si, sib, r"tab\.[a-zA-Z]+ = |tab\.[a-zA-Z]+\s*\+=")
    print("B2  shouldInterceptRequest 里的状态赋值：%d 处（必须包在 view.post{} 内）" % len(risky))
    show(risky)
    guarded = [r for r in risky if "post" in r[1]]
    add(len(guarded) == len(risky) or not risky,
        "B2 shouldInterceptRequest 里没有裸写 Compose 状态（%d 处赋值全部在 post 内）" % len(risky))
    si_ok = "view.post { tab.addMedia" in tabs
    js_ok = "web.post { onOpenVideo" in tabs
    add(si_ok and js_ok, "B2b WebView 回调与 JSBridge 都 post 回主线程")

    # B3 临时 WebView 实例：全仓 `WebView(ctx)` 只允许长驻的标签实例（createWebView 里那个）
    rows = []
    for dirpath, _, files in os.walk(os.path.join(ROOT, "app/src/main/java")):
        for f in files:
            if not f.endswith(".kt"):
                continue
            p = os.path.join(dirpath, f)
            rel = os.path.relpath(p, ROOT)
            txt = open(p, encoding="utf-8").read()
            for m in re.finditer(r"WebView\(ctx\)", txt):
                ln = lineof(txt, m.start())
                rows.append((rel, ln))
    print("B3  `WebView(ctx)` 实例：%d 处" % len(rows))
    for rel, ln in rows:
        print("      %s:%d" % (rel, ln))
    only_tab = len(rows) == 1 and rows[0][0].endswith("web/Tabs.kt")
    add(only_tab, "B3 只剩 createWebView 里一个长驻实例，没有用完不 destroy 的临时 WebView")

    # B4 catch 是否落日志
    rows = []
    missing = []
    for dirpath, _, files in os.walk(os.path.join(ROOT, "app/src/main/java")):
        for f in files:
            if not f.endswith(".kt"):
                continue
            p = os.path.join(dirpath, f)
            rel = os.path.relpath(p, ROOT)
            txt = open(p, encoding="utf-8").read()
            for m in re.finditer(r"catch \(e: Exception\)", txt):
                blk = txt[m.start():m.start() + 260]
                has_log = ("Log." in blk) or ("logW(" in blk)
                rows.append("%s:%d  log=%s" % (rel, lineof(txt, m.start()), has_log))
                if not has_log:
                    missing.append("%s:%d" % (rel, lineof(txt, m.start())))
    print("B4  `catch (e: Exception)` 共 %d 处，未落日志 %d 处" % (len(rows), len(missing)))
    for r in rows:
        print("      " + r)
    add(not missing, "B4 每个 catch 都落日志（缺：%s）" % ",".join(missing))

    print()
    print("=" * 72)
    print("C. P2 顺手项")
    print("=" * 72)
    rl = slice_block(tabs, "fun reload(tab: Tab)")[0]
    add("if (tab.blank) return" in rl and "else if" not in rl, "P2 reload 去掉冗余分支",
        )
    show(hits(rl, lineof(tabs, tabs.find("fun reload(tab: Tab)")), r"."))

    ct = slice_block(tabs, "fun closeTab(tab: Tab)")[0]
    rows = hits(ct, lineof(tabs, tabs.find("fun closeTab(tab: Tab)")), r"coerceAtMost\(tabs\.size - 1\)")
    must(len(rows) == 1, "P2 closeTab 关当前标签的选邻规则统一（先右后左）", rows)

    am = slice_block(tabs, "fun addMedia(urls")[0]
    rows = hits(am, lineof(tabs, tabs.find("fun addMedia(urls")), r"if \(next != media\)")
    must(len(rows) == 1, "P2 addMedia 按内容判变化，不再只看长度", rows)

    ni = slice_block(tabs, "fun normalizeInput(")[0]
    rows = hits(ni, lineof(tabs, tabs.find("fun normalizeInput(")), r"\[a-zA-Z\]\{2,\}")
    must(len(rows) == 1, "P2 normalizeInput 要求字母顶级域（1.5+2 走搜索）", rows)

    ch = slice_block(store, "fun clearHistorySince(")[0]
    rows = hits(ch, lineof(store, store.find("fun clearHistorySince(")), r"cutoff <= 0L")
    must(len(rows) == 1, "P2 clearHistorySince(≤0) 语义写明（range=全部 时清空）", rows)

    # ---- 3 发包与日志策略 ----
    up = read("app/src/main/java/com/cfm/tx/browser/update/Updater.kt")
    no_lan = [n for n in ["LAN_FEED", "192.168.1.213", "8099", "UpdateChannel.LAN"] if n in up]
    must(not no_lan, "3 更新只认 Git，本地源彻底移除", no_lan)
    must("GIT_PROXY" not in up and "throughMirror" not in up,
         "3b 没有镜像改道：apkUrl 一律用清单里的 Git 地址", [])
    must(up.count('"https://raw.githubusercontent.com/CFM-tx/CFM-tx-browser') == 1,
         "3b2 只留 GIT_FEED 一条 raw 清单地址", [])

    st = read("app/src/main/java/com/cfm/tx/browser/ui/SettingsScreen.kt")
    must("更新来源" not in st, "3c 设置页不再露出更新来源与接口地址", [])
    must("版本检查更新" in st, "3d 关于页保留「版本检查更新」按钮", [])

    dv = read("app/src/main/java/com/cfm/tx/browser/ui/DevScreen.kt")
    leak = [n for n in ["Updater.GIT_FEED", "Updater.GIT_PROXY", "Updater.GIT_MIRROR", "Updater.LAN_FEED"] if n in dv]
    must(not leak, "3e 开发者页不再显示发包接口地址", leak)

    lg = read("app/src/main/java/com/cfm/tx/browser/Logging.kt")
    must("object AppLog" in lg and '"logs"' in lg, "3f 日志落本地 files/logs 按天切分", [])
    must("http" not in lg and "OkHttp" not in lg, "3g 日志不联网不上传", [])
    must("UncaughtExceptionHandler" in lg, "3h 崩溃也写本地日志", [])
    must("KEEP_DAYS = 3" in lg, "3j 日志保留 3 天（每三天清空一次）", [])
    must("AppLog.init" in read("app/src/main/java/com/cfm/tx/browser/BrowserApp.kt"), "3i 启动时初始化日志", [])

    # ---- 4 新规：全工程不留 8099 / update_source / 渠道枚举；清单 apkUrl 必须是 Git 域名 ----
    scan_ext = (".kt", ".kts", ".sh", ".ps1", ".md", ".json", ".gradle", ".properties")
    banned = {"8099": [], "update_source": [], "UpdateChannel": [], "publish-lan": []}
    for root, _, fs in os.walk("."):
        if "/.git" in root or "/build" in root or "/.gradle" in root:
            continue
        for f in fs:
            if not f.endswith(scan_ext):
                continue
            fp = os.path.join(root, f)
            if fp.startswith("./release/"):
                continue
            try:
                txt = open(fp, encoding="utf-8", errors="ignore").read()
            except Exception:
                continue
            # 门禁脚本自己在写禁用词，扫描跳过 tools/ 与文档留档
            if "/tools/" in fp.replace("\\", "/") or fp.endswith(".md"):
                continue
            for k in banned:
                if k in txt:
                    banned[k].append(fp)
    for k, hits_ in banned.items():
        must(not hits_, "4 全工程搜不到 %s" % k, [(0, h) for h in hits_[:4]])

    feed = json.load(open("release/latest.json", encoding="utf-8"))
    ok_url = feed.get("apkUrl", "").startswith("https://raw.githubusercontent.com/CFM-tx/CFM-tx-browser/")
    must(ok_url, "4b latest.json 的 apkUrl 是 Git 域名", [] if ok_url else [(0, feed.get("apkUrl", ""))])
    must("LAN_FEED" not in up and "192.168" not in up, "4c 更新端没有局域网源与内网地址", [])

    must(("KEEP_DAYS = 3" in lg) and ("fun prune(" in lg) and ("\"logs\"" in lg or '"logs"' in lg),
         "5 日志保留 3 天并启动/跨天清理", [])
    must("putExtra" not in lg and "upload" not in lg.lower() and "socket" not in lg.lower(),
         "5b 日志没有任何上传调用", [])

    # ---- 4 交互修复 ----
    st = read("app/src/main/java/com/cfm/tx/browser/ui/SettingsScreen.kt")
    must("if (!isDefault)" in st and "RoleManager" in st, "4 默认浏览器横幅按系统真实身份条件渲染", [])
    must("store.devUnlocked.value" in st and "setDevUnlocked(true)" in st, "4b 开发者入口可在关于页连点 7 次打开、关掉后不再显示", [])

    tb = read("app/src/main/java/com/cfm/tx/browser/web/Tabs.kt")
    must("DARK_ON_JS" in tb and "himi-dark" in tb and "applyDarkMode" in tb, "4c 暗夜模式加 CSS 反色兜底，切完立刻可见", [])
    must(tb.count("DARK_ON_JS") >= 3, "4d 每个页面加载后都重新注入反色（跟手翻页不丢）", [])

    hc = read("app/src/main/java/com/cfm/tx/browser/ui/HomeCustomizeScreen.kt")
    must('setHomeSection("home_shortcuts", true)' in hc, "4e 常用网站添加后自动打开磁贴组，起始页立刻能看到", [])
    must("toastShort" in hc, "4f 常用网站添加有成功/重复/空值提示", [])

    dv = read("app/src/main/java/com/cfm/tx/browser/ui/DevScreen.kt")
    must("store.devUnlocked.value" in dv and "setDevUnlocked" in dv, "4g 开发者页有关闭入口", [])

    bs = read("app/src/main/java/com/cfm/tx/browser/ui/BrowserScreen.kt")
    must("暗夜模式已开" in bs, "4h 暗夜模式切换有可见反馈", [])

    # ---- 6 点链接卡顿（1.7.1） ----
    must("var pendingNav by mutableStateOf" in tb, "6a 空标签带 pendingNav 标记", [])
    must("pendingNav = false" in tb.split("override fun onPageStarted")[1].split("override fun onPageFinished")[0],
         "6b 页面一开始导航就清掉 pendingNav", [])
    must("newTab(null, activate = true, pending = true)" in tb, "6c target=_blank 建标签时带 pending", [])
    must("blank && active?.pendingNav != true" in bs, "6d pending 期间不把起始页闪出来", [])
    must("private var spare: WebView?" in tb and "fun warmUp(" in tb and "takeWeb()" in tb,
         "6e 备用 WebView 预热，点链接不现建", [])
    must("controller.warmUp(" in bs, "6f 进入浏览页就开始预热", [])
    must("target=_blank 建标签" in tb, "6g 新标签建起来要记耗时", [])
    fin = tb.split("override fun onPageFinished")[1].split("override fun onReceivedError")[0]
    must("postDelayed(" in fin and fin.index("postDelayed(") < fin.index("Thumbs.capture"),
         "6h 缩略图与视频嗅探挪出加载完成回调", [])
    must("if (tab.id == activeId) tab.thumb" in fin, "6i 只给当前标签拍缩略图", [])
    must("导航\", \"${tab.url.take(90)} 用时" in tb, "6j 每次导航记一条耗时日志", [])
    must("private val seenMedia" in tb and "seenMedia.add(it)" in tb, "6k 视频分片去重，不反复重组界面", [])
    must("tab.url != tab.histUrl" in tb, "6l 同一地址不重复写历史", [])

    so = tb.split("override fun shouldOverrideUrlLoading")[1].split("shouldInterceptRequest")[0]
    must("request.isForMainFrame && !request.isRedirect" in so and "tab.tapPending = true" in so,
         "6m 主框架点击立刻点亮加载反馈", [])
    must("点下去到开始导航" in tb, "6n 记录点击到开始导航的延迟", [])
    must("active?.tapPending == true" in bs, "6o 进度条认点击瞬间的 pending 状态", [])
    must("val pageLoading" not in bs and "snapshotFlow { controller.active()?.loading" in bs,
         "6p 顶层不再直接读 loading，翻页时不整屏重组", [])

    print()
    print("=" * 72)
    print("SUMMARY  PASS=%d  FAIL=%d" % (len(PASSES), len(FAILS)))
    if FAILS:
        print("失败项：")
        for f in FAILS:
            print("  - " + f)
    print("=" * 72)
    return 1 if FAILS else 0


if __name__ == "__main__":
    sys.exit(main())
