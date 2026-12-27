# Arranque en frío hasta el primer dibujo, en la versión publicada antes y en esta, dos veces cada una y alternadas en el mismo Android.
eval "$(sed -n '/^F=/p; /^llena()/p; /^frio()/,/^}/p' .github/pruebas/sesion.sh | sed 's/comprobaciones-sesion/comprobaciones-frio/')"
for v in 1 2; do for q in antes ahora; do
  adb uninstall $P >/dev/null; [ $q = antes ] && a=$(ls /tmp/antes/app/build/outputs/apk/pruebas/*.apk) || a=/tmp/nueva.apk
  adb install "$a" >/dev/null || anota "No se instala $q: MAL"
  llena 1000; sin_asistente; sleep 20; tecla $B; inicio; frio "calentar $q $v"; frio "$q $v"
done; done
adb shell "rm -f $R/gba/Inventado*"; fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-frio-1.txt)"
