#!/system/bin/sh
MODDIR="${0%/*}"
LOG_FILE="$MODDIR/weread_boost.log"
PKG="com.tencent.weread.eink"
ACTIVITY="com.tencent.weread.eink/com.tencent.weread.LauncherActivity"

# 1. 等待系统开机完成
i=0
while [ "$(getprop sys.boot_completed)" != "1" ] && [ "$i" -lt 60 ]; do
  sleep 1
  i=$((i + 1))
done

# 2. 等待用户存储与桌面完全就绪（防止 ActivityManagerService 报 Failed transaction）
i=0
while [ ! -d "/sdcard/Android" ] && [ "$i" -lt 60 ]; do
  sleep 1
  i=$((i + 1))
done
sleep 2

echo "=== InkPalm WeRead Boost $(date '+%Y-%m-%d %H:%M:%S') ===" > "$LOG_FILE"

if ! pm path "$PKG" >/dev/null 2>&1; then
  echo "[SKIP] $PKG not installed" >> "$LOG_FILE"
  exit 0
fi

dumpsys deviceidle whitelist +"$PKG" >>"$LOG_FILE" 2>&1

# 3. 带 --user 0 与重试机制拉起微信读书
attempt=1
while [ "$attempt" -le 3 ]; do
  OUT=$(am start --user 0 -n "$ACTIVITY" -a android.intent.action.MAIN -c android.intent.category.LAUNCHER 2>&1)
  RC=$?
  echo "[Try $attempt rc=$RC] $OUT" >> "$LOG_FILE"
  if [ "$RC" -eq 0 ] && ! echo "$OUT" | grep -qiE "Error|Failure|Exception"; then
    echo "[OK] Launched $ACTIVITY" >> "$LOG_FILE"
    exit 0
  fi
  sleep 3
  attempt=$((attempt + 1))
done

echo "[FAIL] Failed to launch $ACTIVITY after retries" >> "$LOG_FILE"
