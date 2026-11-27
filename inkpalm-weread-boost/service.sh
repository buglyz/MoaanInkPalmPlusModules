#!/system/bin/sh
MODDIR="${0%/*}"
LOG_FILE="$MODDIR/weread_boost.log"
PKG="com.tencent.weread.eink"
ACTIVITY="com.tencent.weread.eink/com.tencent.weread.LauncherActivity"

# 等待系统开机完成
i=0
while [ "$(getprop sys.boot_completed)" != "1" ] && [ "$i" -lt 60 ]; do
  sleep 1
  i=$((i + 1))
done
# 等待桌面与系统服务就绪
sleep 3

echo "=== InkPalm WeRead Boost $(date '+%Y-%m-%d %H:%M:%S') ===" > "$LOG_FILE"

if ! pm path "$PKG" >/dev/null 2>&1; then
  echo "[SKIP] $PKG not installed" >> "$LOG_FILE"
  exit 0
fi

# 保持电池优化白名单，降低后台被杀概率
dumpsys deviceidle whitelist +"$PKG" >>"$LOG_FILE" 2>&1

# 自动拉起微信读书
if am start -n "$ACTIVITY" -a android.intent.action.MAIN -c android.intent.category.LAUNCHER >>"$LOG_FILE" 2>&1; then
  echo "[OK] Launched $ACTIVITY" >> "$LOG_FILE"
else
  echo "[FAIL] Failed to launch $ACTIVITY" >> "$LOG_FILE"
fi
