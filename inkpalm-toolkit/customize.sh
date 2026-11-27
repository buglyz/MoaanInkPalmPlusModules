ui_print "****************************************"
ui_print "  InkPalm Plus Toolkit (三合一调优)"
ui_print "****************************************"
ui_print "- [1] 精简冻结冗余应用 (freeze_list.txt)"
ui_print "- [2] 1GB LZ4 ZRAM 内存优化"
ui_print "- [3] 关闭调试日志 + 深度 Doze + 息屏清后台"
ui_print "- 功能开关: /data/adb/modules/inkpalm_toolkit/config.prop"
ui_print "- 统一日志: /data/adb/modules/inkpalm_toolkit/toolkit.log"
ui_print "- 卸载本模块重启后自动一键还原"
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/uninstall.sh" 0 0 0755
