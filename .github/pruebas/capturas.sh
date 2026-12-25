#!/usr/bin/env bash
# Crea ROMs vacías, recorre la app con el mando y hace capturas.
P=com.bisel.launcher.pruebas
mkdir -p capturas
foto() { sleep "${2:-1.6}"; adb exec-out screencap -p > "capturas/$1.png"; }
tecla() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.35; done; }
ARRIBA=19; ABAJO=20; IZQ=21; DER=22; A=96; B=97; X=99; Y=100; L1=102; R1=103; SEL=109

adb root; sleep 3; adb wait-for-device
adb shell wm size 1920x1080; adb shell wm density 320
adb shell settings put system accelerometer_rotation 0
R=/sdcard/ROMs
adb shell "mkdir -p $R/switch $R/ps3/Muestra.ps3/PS3_GAME $R/ps2 $R/psx $R/psp $R/n3ds $R/nds $R/gba"
adb shell "cd $R/switch && touch 'Cordillera [0100000000010000][v0].nsp' 'Cordillera [0100000000010800][v65536].nsp' 'Nortada.xci' 'Vias muertas.nsp'"
adb shell "cd $R/ps2 && touch 'Marea baja (Spain).chd' 'Kilometro Cero (Europe).iso' 'Salitre.iso' 'Turno de noche.iso' 'Contraluz.iso' 'Fiebre blanca.iso' 'Plaza Mayor.iso' 'Nudo.iso' 'Faro Sur.iso' 'Un titulo realmente largo para ver como se corta.iso'"
adb shell "cd $R/psx && touch 'Hojalata (Disc 1).chd' 'Hojalata (Disc 2).chd' 'Orbita 9.chd'"
adb shell "cd $R/psp && touch 'Orbita.iso' 'Vertigo solar.cso'; cd $R/n3ds && touch 'Kites.cci' 'Brisa.3ds'; cd $R/nds && touch 'Invernadero.nds' 'Jardin.nds'; cd $R/gba && touch 'Uno.gba' 'Dos.gba' 'Tres.gba'"

M=/sdcard/ES-DE/downloaded_media
arte() { # sistema, archivo sin extensión, imagen
  adb shell mkdir -p $M/$1/covers $M/$1/fanart
  adb push .github/pruebas/arte/$3-c.webp "$M/$1/covers/$2.webp" >/dev/null
  adb push .github/pruebas/arte/$3-w.webp "$M/$1/fanart/$2.webp" >/dev/null
}
arte switch 'Cordillera [0100000000010000][v0]' cordillera; arte switch 'Vias muertas' vias
arte ps2 'Marea baja (Spain)' marea; arte ps2 'Kilometro Cero (Europe)' km0; arte ps2 Salitre salitre; arte ps2 'Turno de noche' turno
arte ps2 Contraluz contraluz; arte ps2 'Fiebre blanca' fiebre; arte ps2 'Plaza Mayor' plaza; arte ps2 Nudo nudo
arte psx 'Hojalata (Disc 1)' hojalata; arte psp Orbita orbita; arte psp 'Vertigo solar' vertigo; arte n3ds Kites nortada; arte nds Invernadero invernadero

adb install -r app/build/outputs/apk/pruebas/*.apk || { echo 'No se instala' > capturas/registro.txt; exit 1; }
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -c
adb logcat -G 16M
adb shell am start -W -n $P/com.bisel.launcher.PrincipalActivity
foto 01-permiso 4
adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow
adb shell am force-stop $P
adb shell am start -W -n $P/com.bisel.launcher.PrincipalActivity
foto 02-escaparate 7
tecla $DER $DER; foto 03-escaparate-ps2 3
tecla $A; foto 04-carpeta-ps2 5
tecla $DER $A; foto 05-ficha 3
tecla $Y; foto 06-favorito
tecla $B $B
# Ajustes: recorre los cinco temas.
tecla $L1; foto 07-ajustes
for t in vitrina cartel panoramico tipografico; do
  tecla $DER $R1; foto "08-$t" 3
  tecla $ABAJO; foto "09-$t-abajo" 2
  tecla $L1
done
tecla $DER
# Filas, columnas y tipo de desplazamiento.
tecla $ABAJO $ABAJO $DER $DER $DER $DER $DER $DER $ABAJO $DER $DER $DER $ABAJO $ABAJO $ABAJO $DER $DER; foto 10-ajustes-rejilla
tecla $R1 $DER $DER; tecla $A; foto 11-paginas 3
tecla $B $L1 $ABAJO $ABAJO $ABAJO $ABAJO $ABAJO $ABAJO $ABAJO $A; foto 12-categorias
tecla $B $B $L1 $L1; foto 13-apps 3
adb shell am force-stop $P; adb shell run-as $P true 2>/dev/null
adb shell rm -rf /data/data/$P/shared_prefs

# Dos pantallas: Android dibuja la segunda como una ventana sobre la primera.
adb shell settings put global overlay_display_devices "1240x1080/320"
sleep 3
adb shell am start -W -n $P/com.bisel.launcher.PrincipalActivity
foto 20-doble-escaparate 8
tecla $DER $DER $DER; foto 21-doble-mando 2
tecla $A; foto 22-doble-carpeta 3
tecla $A; foto 23-doble-ficha 3
tecla $B $B $SEL; foto 24-doble-intercambio 3
tecla $SEL $L1 $DER $DER $R1; foto 25-doble-cartel 3
adb shell dumpsys activity activities | grep -E "bisel|Display #" | head -30 > capturas/actividades.txt
adb shell dumpsys display | grep -E "mDisplayId|DisplayInfo\{" | head -12 >> capturas/actividades.txt
adb logcat -b crash -d | head -120 > capturas/fallos.txt
adb logcat -d | grep -E "FATAL|bisel" | head -80 > capturas/registro.txt
curl -sI 'https://thumbnails.libretro.com/Sony%20-%20PlayStation%202/Named_Boxarts/' | head -1 >> capturas/registro.txt
exit 0
