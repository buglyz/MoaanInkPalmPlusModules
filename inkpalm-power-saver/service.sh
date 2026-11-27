#!/system/bin/sh
MODDIR="${0%/*}"
LOG_FILE="$MODDIR/power_saver.log"
KEEP_FILE="$MODDIR/keep_list.txt"
IDLE_DELAY_SEC=180

# 等待系统开机完成
i=0
while [ "$(getprop sys.boot_completed)" != "1" ] && [ "$i" -lt 60 ]; do
  sleep 1
  i=$((i + 1))
done
sleep 5

echo "=== InkPalm Power Saver $(date '+%Y-%m-%d %H:%M:%S') ===" > "$LOG_FILE"

# 1. 关闭墨案冗余后台调试日志（减少磁盘写入与 CPU 唤醒）
setprop persist.debug.moanlog false 2>/dev/null
setprop persist.debug.kernel_log.enable false 2>/dev/null
setprop persist.debug.logcat.enable false 2>/dev/null
setprop persist.debug.logpersistd false 2>/dev/null

# 2. 加快息屏进入深度 Doze 休眠（息屏 1 分钟轻度 Doze，5 分钟深度 Doze）
settings put global device_idle_constants "light_after_inactive_to=60000,light_pre_idle_to=60000,inactive_to=300000,sensing_to=0,locating_to=0,motion_inactive_to=0" 2>/dev/null
echo "[OK] Debug logs disabled & Doze constants applied" >> "$LOG_FILE"

is_kept() {
  pkg="$1"
  if [ -f "$KEEP_FILE" ]; then
    while IFS= read -r line || [ -n "$line" ]; do
      item=$(printf '%s' "$line" | tr -d '\r' | sed 's/#.*//; s/^[[:space:]]*//; s/[[:space:]]*$//')
      [ -z "$item" ] && continue
      [ "$item" = "$pkg" ] && return 0
    done < "$KEEP_FILE"
  fi
  return 1
}

clean_background() {
  cleaned=0
  for entry in $(pm list packages -3 2>/dev/null); do
    pkg="${entry#package:}"
    [ -z "$pkg" ] && continue
    if is_kept "$pkg"; then
      continue
    fi
    am force-stop "$pkg" >/dev/null 2>&1
    cleaned=$((cleaned + 1))
  done
  am kill-all >/dev/null 2>&1
  dumpsys deviceidle force-idle >/dev/null 2>&1
  echo "[$(date '+%H:%M:%S')] Screen-off cleanup done: stopped=$cleaned, forced deep doze" >> "$LOG_FILE"
}

# 3. 低功耗息屏监听循环（每 60 秒检查一次，单次息屏满 3 分钟仅清理一次）
(
  off_sec=0
  cleaned_this_sleep=0
  while true; do
    sleep 60
    if dumpsys power 2>/dev/null | grep -q "mWakefulness=Awake"; then
      off_sec=0
      cleaned_this_sleep=0
    else
      if [ "$cleaned_this_sleep" -eq 0 ]; then
        off_sec=$((off_sec + 60))
        if [ "$off_sec" -ge "$IDLE_DELAY_SEC" ]; then
          clean_background
          cleaned_this_sleep=1
        fi
      fi
    fi
  done
) &
