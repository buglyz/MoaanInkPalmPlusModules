#!/system/bin/sh
MODDIR="${0%/*}"
LOG_FILE="$MODDIR/toolkit.log"
CONF_FILE="$MODDIR/config.prop"
FREEZE_FILE="$MODDIR/freeze_list.txt"
KEEP_FILE="$MODDIR/keep_list.txt"

# 默认配置
ENABLE_DEBLOAT=1
ENABLE_ZRAM=1
ZRAM_SIZE_MB=1024
ENABLE_POWER_SAVER=1
SCREEN_OFF_CLEAN_SEC=180

# 加载自定义配置
if [ -f "$CONF_FILE" ]; then
  . "$CONF_FILE" 2>/dev/null
fi

# 等待系统开机完成
i=0
while [ "$(getprop sys.boot_completed)" != "1" ] && [ "$i" -lt 60 ]; do
  sleep 1
  i=$((i + 1))
done
sleep 3

echo "=== InkPalm Toolkit $(date '+%Y-%m-%d %H:%M:%S') ===" > "$LOG_FILE"

# ---------- 1. ZRAM 内存优化 ----------
setup_zram() {
  ZRAM_DEV="/dev/block/zram0"
  ZRAM_SYS="/sys/block/zram0"
  if [ ! -e "$ZRAM_DEV" ] || [ ! -d "$ZRAM_SYS" ]; then
    echo "[ZRAM] zram0 not found, skip" >> "$LOG_FILE"
    return
  fi
  if grep -q "$ZRAM_DEV" /proc/swaps 2>/dev/null; then
    swapoff "$ZRAM_DEV" 2>>"$LOG_FILE"
  fi
  echo 1 > "$ZRAM_SYS/reset" 2>>"$LOG_FILE"
  if grep -q "lz4" "$ZRAM_SYS/comp_algorithm" 2>/dev/null; then
    echo lz4 > "$ZRAM_SYS/comp_algorithm" 2>>"$LOG_FILE"
  fi
  echo $((ZRAM_SIZE_MB * 1024 * 1024)) > "$ZRAM_SYS/disksize" 2>>"$LOG_FILE"
  mkswap "$ZRAM_DEV" >>"$LOG_FILE" 2>&1
  swapon "$ZRAM_DEV" >>"$LOG_FILE" 2>&1
  echo 100 > /proc/sys/vm/swappiness 2>/dev/null
  echo 0 > /proc/sys/vm/page-cluster 2>/dev/null
  echo 80 > /proc/sys/vm/vfs_cache_pressure 2>/dev/null
  echo "[ZRAM] OK: ${ZRAM_SIZE_MB}MB $(cat "$ZRAM_SYS/comp_algorithm" 2>/dev/null)" >> "$LOG_FILE"
}

# ---------- 2. 精简冻结 ----------
is_protected() {
  case "$1" in
    android|com.android.systemui|com.android.settings|com.moan.launcher.epd305|com.softwinner.einklaunchrecent|com.topjohnwu.magisk|com.android.documentsui|com.android.packageinstaller)
      return 0 ;;
    *)
      return 1 ;;
  esac
}

run_debloat() {
  if [ ! -f "$FREEZE_FILE" ]; then
    return
  fi
  count=0
  while IFS= read -r raw || [ -n "$raw" ]; do
    pkg=$(printf '%s' "$raw" | tr -d '\r' | sed 's/#.*//; s/^[[:space:]]*//; s/[[:space:]]*$//')
    [ -z "$pkg" ] && continue
    is_protected "$pkg" && continue
    if pm path "$pkg" >/dev/null 2>&1; then
      if pm disable-user --user 0 "$pkg" >/dev/null 2>&1; then
        count=$((count + 1))
      fi
    fi
  done < "$FREEZE_FILE"
  echo "[DEBLOAT] frozen=$count" >> "$LOG_FILE"
}

# ---------- 3. 深度省电与息屏清后台 ----------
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
    is_kept "$pkg" && continue
    am force-stop "$pkg" >/dev/null 2>&1
    cleaned=$((cleaned + 1))
  done
  am kill-all >/dev/null 2>&1
  dumpsys deviceidle force-idle >/dev/null 2>&1
  echo "[POWER $(date '+%H:%M:%S')] cleaned=$cleaned, deep-doze forced" >> "$LOG_FILE"
}

setup_power_saver() {
  setprop persist.debug.moanlog false 2>/dev/null
  setprop persist.debug.kernel_log.enable false 2>/dev/null
  setprop persist.debug.logcat.enable false 2>/dev/null
  setprop persist.debug.logpersistd false 2>/dev/null
  settings put global device_idle_constants "light_after_inactive_to=60000,light_pre_idle_to=60000,inactive_to=300000,sensing_to=0,locating_to=0,motion_inactive_to=0" 2>/dev/null
  echo "[POWER] Debug logs off & Doze optimized" >> "$LOG_FILE"

  (
    off_sec=0
    done_this_sleep=0
    while true; do
      sleep 60
      if dumpsys power 2>/dev/null | grep -q "mWakefulness=Awake"; then
        off_sec=0
        done_this_sleep=0
      else
        if [ "$done_this_sleep" -eq 0 ]; then
          off_sec=$((off_sec + 60))
          if [ "$off_sec" -ge "$SCREEN_OFF_CLEAN_SEC" ]; then
            clean_background
            done_this_sleep=1
          fi
        fi
      fi
    done
  ) &
}

# 按顺序执行启用项
[ "$ENABLE_ZRAM" = "1" ] && setup_zram
[ "$ENABLE_DEBLOAT" = "1" ] && run_debloat
[ "$ENABLE_POWER_SAVER" = "1" ] && setup_power_saver
