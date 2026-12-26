# Los temas de Bisel, uno a uno, y los formatos.
sin_asistente; sleep 14
abre_ajuste 0; tecla $ARRIBA; foto t00-aspecto 1.5; tecla $A; foto t01-temas 3
n=0; for t in portatil plataformas recreativa carreras vectorial poligonos mazmorra estrategia radar disco placa vidrio mapa coleccion; do
  n=$((n+1)); f=$((n/3)); c=$((n%3)); abre_ajuste 0; tecla $ARRIBA $A; sleep 1; [ $f = 0 ] || veces $f $ABAJO; [ $c = 0 ] || veces $c $DER; tecla $A; foto t02-$t 1.5; inicio; foto t03-$t-inicio 2.5; tecla $ABAJO; tecla $A; foto t04-$t-consola 2
done
fallos 1
# Formatos
formato() { abre_ajuste 0; tecla $DER; }
formato; inicio; tecla $DER $ABAJO; foto t11-vitrina 3
formato; inicio; tecla $DER $ABAJO $A; foto t12-cartel 3
formato; inicio; tecla $DER $ABAJO $A; foto t13-panoramico 3
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
abre_ajuste 0; tecla $ARRIBA $A; tecla $DER $DER; tecla $ABAJO; tecla $A; foto t20-doble 2; inicio; foto t21-doble-inicio 3
abre_ajuste 0; tecla $ARRIBA $A; tecla $A; foto t22-sin-tema 2; inicio; foto t23-sin-tema-inicio 3
adb shell settings put global overlay_display_devices none; fallos 2; anota "Cierres: $(cat $S/fallos-ambientes-*.txt | grep -c 'Process: com.bisel')"
