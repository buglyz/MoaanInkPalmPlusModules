ui_print "****************************************"
ui_print "  InkPalm Plus ZRAM 1GB (LZ4 内存优化)"
ui_print "****************************************"
ui_print "- 启用 1024MB LZ4 ZRAM 压缩交换内存"
ui_print "- 设置 vm.page-cluster=0, swappiness=100"
ui_print "- 运行日志: /data/adb/modules/inkpalm_zram/zram.log"
ui_print "- 禁用或卸载本模块重启后自动恢复原厂"
set_perm "$MODPATH/service.sh" 0 0 0755
