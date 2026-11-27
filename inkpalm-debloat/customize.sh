ui_print "****************************************"
ui_print "  InkPalm Plus Debloat (墨案精简冻结)"
ui_print "****************************************"
ui_print "- 默认冻结 18 个冗余系统/预装应用"
ui_print "- 清单路径: /data/adb/modules/inkpalm_debloat/freeze_list.txt"
ui_print "- 运行日志: /data/adb/modules/inkpalm_debloat/freeze.log"
ui_print "- 卸载本模块重启后将自动全部解冻恢复"
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/uninstall.sh" 0 0 0755
