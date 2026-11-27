#!/system/bin/sh
MODDIR="${0%/*}"
FREEZE_FILE="$MODDIR/freeze_list.txt"

(
  i=0
  while [ "$(getprop sys.boot_completed)" != "1" ] && [ "$i" -lt 60 ]; do
    sleep 1
    i=$((i + 1))
  done
  sleep 3

  # 1. 解冻清单中的所有应用
  if [ -f "$FREEZE_FILE" ]; then
    while IFS= read -r raw || [ -n "$raw" ]; do
      pkg=$(printf '%s' "$raw" | tr -d '\r' | sed 's/#.*//; s/^[[:space:]]*//; s/[[:space:]]*$//')
      [ -z "$pkg" ] && continue
      pm enable "$pkg" >/dev/null 2>&1
    done < "$FREEZE_FILE"
  fi

  # 2. 恢复原厂 Doze 配置与日志开关
  settings delete global device_idle_constants 2>/dev/null
  setprop persist.debug.moanlog true 2>/dev/null
) &
