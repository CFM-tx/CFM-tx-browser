#!/usr/bin/env bash
# 出包前门禁：把「承诺过要修的东西」写成可执行的断言，任一条失败就别发版
set -uo pipefail
cd "$(dirname "$0")/.."
fail=0
chk() { # chk <名称> <期望次数> <命令>
  local name="$1" want="$2" got
  got=$(eval "$3")
  if [ "$got" = "$want" ]; then printf "PASS  %-38s %s\n" "$name" "$got"
  else printf "FAIL  %-38s got=%s want=%s\n" "$name" "$got" "$want"; fail=1; fi
}
MENU=app/src/main/java/com/cfm/tx/browser/ui/BrowseMenu.kt
SET=app/src/main/java/com/cfm/tx/browser/ui/SettingsScreen.kt

# 1) 设置入口全仓只留一个（菜单头部齿轮），菜单列表里不许再出现「设置」行
chk "菜单里没有第二处设置入口" 0 "grep -c 'MenuRow(Icons.Outlined.Settings' $MENU"
chk "设置齿轮仍在菜单头部" 1 "grep -c 'MenuCircle(Icons.Outlined.Settings' $MENU"

# 2) 菜单只剩当前网页的 6 行动作（书签与历史记录留在列表里，四宫格是快捷图标）
chk "菜单 6 行动作" 6 "grep -c '^ *MenuRow(' $MENU"
chk "书签与历史记录仍在" 1 "grep -c '书签与历史记录' $MENU"

# 3) 设置页没有空实现的行（点进去什么都没发生的死入口）
chk "设置页无空 onClick 行" 0 "grep -c 'arrow = false) {}' $SET"

# 4) 更新通道：局域网 + 两道公网镜像齐备，且镜像会把 apkUrl 改道
chk "更新镜像与代理常量" 2 "grep -c 'const val GIT_MIRROR\|const val GIT_PROXY' app/src/main/java/com/cfm/tx/browser/update/Updater.kt"
chk "镜像改道 apkUrl" 1 "grep -c 'throughMirror(rawApk' app/src/main/java/com/cfm/tx/browser/update/Updater.kt"

# 5) 液态玻璃：浮层不许再自写 C.sheet / C.glass 的 glass 调用
chk "菜单用液态玻璃" 2 "grep -c 'liquidGlass' $MENU"

exit $fail
