# $1 = folder, $2 = tool name. Runs from /data/local/tmp (app data cannot load the vendor NPU library).
D=/data/local/tmp/fitnpu-app
mkdir -p $D && cp -f "$1/$2" $D/$2 && chmod 755 $D/$2 || { echo "could not copy $2"; exit 99; }
ADSP_LIBRARY_PATH="/vendor/dsp/cdsp;/vendor/lib/rfsa/adsp;/vendor/dsp" $D/$2
r=$?
rm -rf $D
exit $r
