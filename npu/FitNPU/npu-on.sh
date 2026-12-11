#!/system/bin/sh
# Pocket FIT NPU on: starts the Hexagon NPU (CDSP) until the next restart. Safe to run again.
KO_SHA=541140adf9a39d682d77c482893e6cee5bd04cd87af7311e74d37079bb26e018
KO=${NPU_KO:-$(dirname "$0")/npu_enable.ko}
LOG=${NPU_LOG:-/storage/emulated/0/Download/FitNPU/npu-on-result.txt}
say() { echo "$(date '+%F %T') $*" >> "$LOG"; }
cdsp_dir() {
  for r in /sys/class/remoteproc/remoteproc*; do
    [ "$(cat $r/name 2>/dev/null)" = "32300000.remoteproc-cdsp" ] && { echo $r; return; }
  done
}
cdsp_state() { r=$(cdsp_dir); [ -n "$r" ] && cat $r/state || echo absent; }
st=$(cdsp_state)
if [ "$st" = "running" ]; then
  say "NPU already ON"
else
  model=$(getprop ro.product.model); kr=$(uname -r)
  if [ "$model" != "Pocket FIT" ]; then say "STOP: not the Pocket FIT ($model), nothing loaded"; exit 1; fi
  if [ "$kr" != "6.1.75-android14-11-maybe-dirty" ]; then say "STOP: kernel $kr is new (firmware update?), module NOT loaded"; exit 1; fi
  if [ ! -f "$KO" ]; then say "STOP: $KO missing"; exit 1; fi
  if [ "$(sha256sum "$KO" | cut -d' ' -f1)" != "$KO_SHA" ]; then say "STOP: module file changed, not loaded"; exit 1; fi
  if ! grep -q '^npu_enable ' /proc/modules; then
    /system/bin/insmod "$KO"; say "insmod rc=$?"
  fi
  i=0
  while [ $i -lt 15 ] && [ -z "$(cdsp_dir)" ]; do sleep 1; i=$((i+1)); done
  r=$(cdsp_dir)
  if [ -z "$r" ]; then say "STOP: no NPU processor entry appeared"; exit 1; fi
  if [ -e /sys/kernel/boot_cdsp/boot ]; then echo 1 > /sys/kernel/boot_cdsp/boot; else echo start > $r/state; fi
  i=0
  while [ $i -lt 30 ] && [ "$(cdsp_state)" != "running" ]; do sleep 1; i=$((i+1)); done
  st=$(cdsp_state)
  say "NPU state: $st"
  if [ "$st" != "running" ]; then exit 1; fi
fi
chmod 0666 /dev/adsprpc-smd 2>/dev/null
setprop vendor.fastrpc.disable.cdsprpcd.daemon 0
start vendor.cdsprpcd 2>/dev/null
sleep 2
say "NPU ON (cdsprpcd $(getprop init.svc.vendor.cdsprpcd))"
exit 0
