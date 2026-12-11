# $1 = module zip
d=/data/adb/modules/fitnpu
if [ -d $d ] && { [ -f $d/disable ] || [ -f $d/remove ]; }; then
  rm -f $d/disable $d/remove
  echo "[*] Module switched on again."
else
  echo "[*] Installing the module..."
  magisk --install-module "$1" || { echo "FAILED: magisk --install-module"; exit 1; }
fi
echo "[*] From the next restart the NPU turns on about 10 s after each start."
echo DONE
