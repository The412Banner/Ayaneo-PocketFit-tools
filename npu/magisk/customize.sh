[ "$(getprop ro.product.model)" = "Pocket FIT" ] || abort "! Not a Pocket FIT - not installed"
ui_print "- Pocket FIT NPU: the NPU turns on about 10 s after each boot"
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/npu-on.sh" 0 0 0755
set_perm "$MODPATH/npu_enable.ko" 0 0 0644
