ui_print "****************************************"
ui_print "  InkPalm WeRead Boost (微信读书加速)"
ui_print "****************************************"
ui_print "- 开机完成后自动启动微信读书墨水屏版"
ui_print "- 自动加入电池优化白名单，减少后台被杀"
ui_print "- 禁用或卸载本模块重启后即关闭自启"
set_perm "$MODPATH/service.sh" 0 0 0755
