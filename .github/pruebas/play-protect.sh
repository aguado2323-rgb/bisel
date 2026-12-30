#!/bin/bash
# Instala cada APK de /tmp/apks con Play Protect encendido y escribe lo que contesta.
adb wait-for-device
adb shell settings put global verifier_verify_adb_installs 1
adb shell settings put global package_verifier_user_consent 1
echo "ABI: $(adb shell getprop ro.product.cpu.abilist)"
echo "Verificador: $(adb shell settings get global package_verifier_user_consent) $(adb shell settings get global verifier_verify_adb_installs)"
sleep 60
adb shell dumpsys package com.android.vending | grep -m1 versionName
adb shell dumpsys package com.google.android.gms | grep -m1 versionName
textos() { adb shell uiautomator dump /sdcard/v.xml > /dev/null 2>&1; adb shell cat /sdcard/v.xml 2>/dev/null | grep -oE 'text="[^"]+"' | sort -u | tr '\n' ' '; }
for vuelta in 1 2; do
  for f in /tmp/apks/*.apk; do
    n=$(basename $f .apk)
    echo "######## vuelta $vuelta: $n"
    adb logcat -c
    timeout 120 adb install --no-incremental -r $f > /tmp/res.txt 2>&1 &
    p=$!
    for s in 1 2 3 4 5 6 7 8; do
      sleep 7; kill -0 $p 2>/dev/null || break
      t=$(textos); echo "  [$((s*7)) s] $t"
      if grep -qiE "blocked|harmful|unsafe|Got it" <<< "$t"; then adb shell input keyevent 4; fi
    done
    wait $p; echo "  AL ACABAR: $(textos)"; echo "  RESULTADO: $(tr '\n' ' ' < /tmp/res.txt)"
    adb logcat -d | grep -iE "VerifyApps|verdict|PlayProtect" | grep -viE "token" | cut -c1-260 | tail -25
    adb shell input keyevent 3; adb uninstall com.bisel.launcher.diagnostico > /dev/null 2>&1; adb uninstall com.bisel.launcher > /dev/null 2>&1; adb uninstall com.bisel.launcher.pruebas > /dev/null 2>&1
    sleep 3
  done
done
exit 0
