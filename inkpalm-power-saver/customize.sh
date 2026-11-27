ui_print "****************************************"
ui_print "  InkPalm Power Saver (深度省电与清后台)"
ui_print "****************************************"
ui_print "- 关闭墨案冗余持久化调试日志"
ui_print "- 优化 Doze 参数，息屏更快进入深度休眠"
ui_print "- 息屏 3 分钟自动清理非白名单第三方后台"
ui_print "- 白名单: /data/adb/modules/inkpalm_power_saver/keep_list.txt"
ui_print "- 卸载本模块重启后自动恢复原厂设置"
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/uninstall.sh" 0 0 0755
