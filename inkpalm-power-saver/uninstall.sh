#!/system/bin/sh
# 卸载模块时恢复原厂 Doze 配置与默认日志开关
(
  i=0
  while [ "$(getprop sys.boot_completed)" != "1" ] && [ "$i" -lt 60 ]; do
    sleep 1
    i=$((i + 1))
  done
  sleep 3
  settings delete global device_idle_constants 2>/dev/null
  setprop persist.debug.moanlog true 2>/dev/null
) &
