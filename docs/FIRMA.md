# La firma de Bisel

Android solo acepta una actualización si va firmada con la misma clave que lo instalado. Por eso la clave de las versiones publicadas es privada: solo está en el ordenador de quien publica y en los secretos de GitHub.

`app/pruebas.jks` es otra cosa: una clave pública para compilar en local y para el flujo Capturas. Con ella no se publica nada.

## Crear la clave, una sola vez

Hace falta un ordenador con `openssl`: macOS y Linux lo traen, y en Windows viene con [Git](https://git-scm.com/download/win).

1. Baja [`crear-clave.sh`](../herramientas/crear-clave.sh) y ejecútalo con `bash crear-clave.sh`. En Windows, desde PowerShell: `& "C:\Program Files\Git\bin\bash.exe" crear-clave.sh`. Deja tres archivos en la carpeta `bisel-clave` de tu usuario.
2. En GitHub, abre [Settings, Secrets and variables, Actions](https://github.com/aguado2323-rgb/bisel/settings/secrets/actions) y crea dos secretos con New repository secret:
   - `BISEL_KEYSTORE_BASE64`: todo el contenido de `bisel.p12.txt`.
   - `BISEL_KEYSTORE_PASSWORD`: el contenido de `contrasena.txt`.
3. Guarda una copia de la carpeta fuera del ordenador, por ejemplo en un gestor de contraseñas. GitHub no deja volver a leer un secreto, y sin la clave no se pueden publicar actualizaciones.

No subas esos archivos al repositorio ni los pegues en ningún chat. Mientras falten los secretos, el flujo Compilar APK se detiene y no publica.

## Pasar de la edición de pruebas

La versión nueva es otra app para Android, así que se instala al lado de la de pruebas. No la desinstales hasta el final.

1. En la de pruebas: Ajustes, Sistema, Guardar copia de los ajustes. Queda en `Bisel/ajustes.json`.
2. Instala la nueva y dale el permiso de archivos.
3. En la nueva: Ajustes, Sistema, Recuperar copia de los ajustes.
4. Vuelve a elegir la carpeta de ROMs y los fondos de pantalla propios, y a conectar tus cuentas.
5. Si usas otra carpeta de partidas para algún emulador, vuelve a elegirla. Comprueba con un juego que las encuentra.
6. Pon la nueva como inicio y desinstala la de pruebas.

| Qué | Qué pasa |
|---|---|
| Partidas de los emuladores | No se tocan: son de cada emulador |
| Copias de partidas, imágenes, manuales y estilos | Siguen en la carpeta `Bisel` |
| Aspecto, favoritos, notas, títulos y tiempo total de cada juego | Vienen en la copia de los ajustes |
| Cuentas y contraseñas | Hay que ponerlas otra vez: la copia no las lleva a propósito |
| Tiempo de cada día, en Tu tiempo | Se pierde: la copia no lo lleva |
| Descripciones y datos de los juegos | Se vuelven a buscar |
| Widgets | Hay que ponerlos otra vez |
| Emuladores | Siguen instalados. La primera actualización de cada uno pide confirmación |
