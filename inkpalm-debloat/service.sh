#!/system/bin/sh
MODDIR="${0%/*}"
LIST_FILE="$MODDIR/freeze_list.txt"
LOG_FILE="$MODDIR/freeze.log"

is_protected() {
  case "$1" in
    android|com.android.systemui|com.android.settings|com.moan.launcher.epd305|com.softwinner.einklaunchrecent|com.topjohnwu.magisk|com.android.documentsui|com.android.packageinstaller)
      return 0
      ;;
    *)
      return 1
      ;;
  esac
}

# 等待系统开机完成（最多等待 60 秒）
i=0
while [ "$(getprop sys.boot_completed)" != "1" ] && [ "$i" -lt 60 ]; do
  sleep 1
  i=$((i + 1))
done
sleep 3

echo "=== InkPalm Debloat $(date '+%Y-%m-%d %H:%M:%S') ===" > "$LOG_FILE"

if [ ! -f "$LIST_FILE" ]; then
  echo "freeze_list.txt not found, exiting." >> "$LOG_FILE"
  exit 0
fi

count=0
skipped=0
while IFS= read -r raw_line || [ -n "$raw_line" ]; do
  pkg=$(printf '%s' "$raw_line" | tr -d '\r' | sed 's/#.*//; s/^[[:space:]]*//; s/[[:space:]]*$//')
  [ -z "$pkg" ] && continue

  if is_protected "$pkg"; then
    echo "[SKIP-PROTECTED] $pkg" >> "$LOG_FILE"
    skipped=$((skipped + 1))
    continue
  fi

  if pm path "$pkg" >/dev/null 2>&1; then
    if pm disable-user --user 0 "$pkg" >/dev/null 2>&1; then
      echo "[FROZEN] $pkg" >> "$LOG_FILE"
      count=$((count + 1))
    else
      echo "[FAIL] $pkg" >> "$LOG_FILE"
    fi
  else
    echo "[NOT-INSTALLED] $pkg" >> "$LOG_FILE"
  fi
done < "$LIST_FILE"

echo "Summary: frozen=$count skipped=$skipped" >> "$LOG_FILE"
