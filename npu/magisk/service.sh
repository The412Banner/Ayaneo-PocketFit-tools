#!/system/bin/sh
# Pocket FIT NPU: start the Hexagon NPU after boot. Crash guard: if the last attempt never
# finished (device crashed while starting it), disable this module instead of trying again.
MODDIR=${0%/*}
LOG=$MODDIR/npu.log
if [ -f "$MODDIR/.attempt" ]; then
  echo "$(date '+%F %T') last attempt did not finish -> module disabled (re-enable in Magisk to retry)" >> "$LOG"
  rm -f "$MODDIR/.attempt"; touch "$MODDIR/disable"; sync
  exit 0
fi
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 2; done
sleep 10
touch "$MODDIR/.attempt"; sync
NPU_KO="$MODDIR/npu_enable.ko" NPU_LOG="$LOG" /system/bin/sh "$MODDIR/npu-on.sh"
rm -f "$MODDIR/.attempt"; sync
D=/storage/emulated/0/Download/FitNPU
mkdir -p "$D" 2>/dev/null && cp -f "$LOG" "$D/npu-boot.log" 2>/dev/null
exit 0
