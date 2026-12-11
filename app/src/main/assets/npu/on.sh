# $1 = folder with npu_enable.ko and npu-on.sh
D=/data/local/tmp/fitnpu-app
mkdir -p $D && cp -f "$1/npu_enable.ko" "$1/npu-on.sh" $D/ || { echo "FAILED: could not copy the files"; exit 1; }
rm -f $D/on.log
echo "[*] Starting the NPU (can take up to a minute)..."
NPU_KO=$D/npu_enable.ko NPU_LOG=$D/on.log /system/bin/sh $D/npu-on.sh
rc=$?
cat $D/on.log 2>/dev/null
dmesg 2>/dev/null | grep -i -E 'remoteproc-cdsp|npu_enable' | grep -v 'avc:' | tail -n 4
rm -rf $D
if [ $rc = 0 ]; then echo DONE; else echo "FAILED: the NPU did not start"; fi
exit $rc
