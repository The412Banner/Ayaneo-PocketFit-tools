s=absent
for r in /sys/class/remoteproc/remoteproc*; do
  [ "$(cat $r/name 2>/dev/null)" = "32300000.remoteproc-cdsp" ] && s=$(cat $r/state 2>/dev/null)
done
echo "npu=$s"
echo "model=$(getprop ro.product.model)"
echo "kernel=$(uname -r)"
echo "rpcd=$(getprop init.svc.vendor.cdsprpcd)"
d=/data/adb/modules/fitnpu
m=none
[ -d $d ] && m=on
[ -f $d/disable ] && m=off
[ -f $d/remove ] && m=removing
[ -d /data/adb/modules_update/fitnpu ] && m=pending
echo "module=$m"
echo "bootlog=$(tail -n 1 $d/npu.log 2>/dev/null)"
echo "loaded=$(grep -c '^npu_enable ' /proc/modules 2>/dev/null)"
