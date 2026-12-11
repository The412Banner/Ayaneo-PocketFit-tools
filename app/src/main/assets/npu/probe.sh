case "$1" in
  node)
    ls -l /dev/adsprpc-smd /dev/fastrpc-cdsp 2>/dev/null
    [ -e /dev/adsprpc-smd ] || [ -e /dev/fastrpc-cdsp ]
    ;;
  kmsg)
    n=$(dmesg 2>/dev/null | grep -i 'cdsp' | grep -v 'avc:' | grep -i -c -E 'crash|fatal|subsystem failure')
    echo "problem lines: $n"
    dmesg 2>/dev/null | grep -i 'cdsp' | grep -v 'avc:' | tail -n 3
    [ "$n" = 0 ]
    ;;
esac
