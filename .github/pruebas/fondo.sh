# Los fondos animados uno a uno, midiendo lo que gastan la app y el Android virtual.
mide() { anota "$1: app $(adb shell dumpsys meminfo $P 2>/dev/null | grep -E 'TOTAL PSS|Graphics:|GL mtrack|Native Heap:' | tr -s ' ' | tr '\n' ' ' | cut -c1-200) | emulador $(ps -eo rss,comm | grep -i qemu | awk '{s+=$1} END {print int(s/1024)" MB"}') | libre $(free -m | awk '/Mem/ {print $7}') MB"; }
sin_asistente; mide inicio
abre_ajuste 0; veces 5 $ABAJO; tecla $A $DER; sleep 2; tecla $DER $DER; foto f02-animado 3; mide ajustes
tecla $ABAJO; for t in aurora niebla luces trama ondas; do inicio; foto "f03-$t-inicio" 3; mide $t; abre_ajuste 0; veces 5 $ABAJO; tecla $A $ABAJO $DER; sleep 2; mide "$t-ajustes"; done
adb devices | tee -a $S/comprobaciones-$PARTE.txt; sudo dmesg 2>/dev/null | grep -iE "killed|oom|segfault|qemu" | tail -5 | tee -a $S/comprobaciones-$PARTE.txt
fallos 1
