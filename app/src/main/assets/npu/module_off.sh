d=/data/adb/modules/fitnpu
rm -rf /data/adb/modules_update/fitnpu
if [ -d $d ]; then
  touch $d/remove || { echo "FAILED: could not mark the module"; exit 1; }
  echo "[*] The module is removed at the next restart. The NPU stays on until then."
else
  echo "[*] The module is not installed."
fi
echo DONE
