#!/system/bin/sh
MODDIR="${0%/*}"
LIST_FILE="$MODDIR/freeze_list.txt"

# 卸载模块时在后台等待系统就绪后自动解冻清单中的所有应用
(
  i=0
  while [ "$(getprop sys.boot_completed)" != "1" ] && [ "$i" -lt 60 ]; do
    sleep 1
    i=$((i + 1))
  done
  sleep 3

  if [ -f "$LIST_FILE" ]; then
    while IFS= read -r raw_line || [ -n "$raw_line" ]; do
      pkg=$(printf '%s' "$raw_line" | tr -d '\r' | sed 's/#.*//; s/^[[:space:]]*//; s/[[:space:]]*$//')
      [ -z "$pkg" ] && continue
      pm enable "$pkg" >/dev/null 2>&1
    done < "$LIST_FILE"
  fi
) &
