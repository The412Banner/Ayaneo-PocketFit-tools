Pocket FIT NPU v1.0.0 - turn on the AI chip (NPU) of the KONKR / AYANEO Pocket FIT
==================================================================================
The Pocket FIT (Snapdragon G3 Gen 3) ships with its AI chip switched off. These files switch
it on. Nothing is flashed and nothing permanent is changed: restart the device and it is off
again (unless you install the automatic module below).

ONLY FOR: Pocket FIT (model "Pocket FIT"), kernel 6.1.75-android14-11-maybe-dirty.
The files check this themselves and do nothing on any other device or firmware.

Tested on ONE Pocket FIT (December 2026): the NPU starts, runs test code, and comes on by
itself after a restart with the module. No warranty. Use at your own risk.

A) AUTOMATIC AT EVERY START (needs Magisk root)
   1. Magisk app > Modules > Install from storage > pick fitnpu-magisk-v1.0.0.zip
   2. Restart.
   About 10 seconds after each start the NPU turns on.
   Off again: Magisk > Modules > switch "Pocket FIT NPU" off (or remove it) > restart.
   Safety: if the device ever crashes while the module starts the NPU, the module switches
   itself off at the next start.

B) ONE TIME, UNTIL THE NEXT RESTART (no Magisk needed)
   1. Unzip this file so the folder "FitNPU" sits in Download (Download/FitNPU/npu-on.sh).
   2. Open Termux (or any terminal app) and type ONE of these lines:
        with Magisk root:     su -c sh /sdcard/Download/FitNPU/npu-on.sh
        without root (stock): /product/bin/xsu sh /sdcard/Download/FitNPU/npu-on.sh
   3. Open Download/FitNPU/npu-on-result.txt. The last line should say "NPU ON".
      A line starting with STOP tells you why nothing was done.
   Off again: restart the device.

IF THE DEVICE FREEZES OR GOES BLACK (did not happen in our tests)
   Hold the power button about 15 seconds until it restarts. The NPU is off again after that.

GOOD TO KNOW
   - AI chat apps: on this chip the "matrix unit" gives garbage text. In apps based on
     llama.cpp set GGML_HEXAGON_NHMX=0, then the answers are correct (and it was about 40 %
     faster than the CPU in our test).
   - The Pocket FIT has no Qualcomm AI runtime files of its own; an app must bring its own
     (Hexagon V75).
   - A firmware update can change the kernel. Then these files refuse to run until updated.

CHECK THAT IT WORKS (optional, as root in a terminal)
   cp /sdcard/Download/FitNPU/npu_ping /data/local/tmp/ && chmod 755 /data/local/tmp/npu_ping
   ADSP_LIBRARY_PATH="/vendor/dsp/cdsp;/vendor/lib/rfsa/adsp;/vendor/dsp" /data/local/tmp/npu_ping
     -> "remote_handle64_open(...) = 0" means the NPU loaded and ran a code module.
   npu_check and npu_check_unsigned work the same way and list what the chip can do.

CREDITS
   Method and kernel module source: yantalibal-null (https://github.com/yantalibal-null/Nexagon-sm8750)
   Device tree hints: the Armada OS project
   Packaged and tested on the Pocket FIT by The412Banner
