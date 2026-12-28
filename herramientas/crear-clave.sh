#!/usr/bin/env bash
# Crea la clave privada con la que se firma Bisel. Se ejecuta una sola vez, en tu ordenador y fuera del repositorio.
# Uso: bash crear-clave.sh [carpeta]     Por defecto, ~/bisel-clave
set -euo pipefail
umask 077
D=${1:-$HOME/bisel-clave}
[ ! -e "$D/bisel.p12" ] || { echo "Ya hay una clave en $D. No se ha tocado."; exit 1; }
mkdir -p "$D"
D=$(cd "$D" && pwd)
if git -C "$D" rev-parse --is-inside-work-tree > /dev/null 2>&1; then echo "Esa carpeta está dentro de un repositorio. Elige otra."; exit 1; fi
# Se trabaja dentro de la carpeta y con nombres sueltos: el openssl de Git Bash, en Windows, no entiende las rutas de tipo /c/Users.
cd "$D"
export MSYS_NO_PATHCONV=1
trap 'rm -f k.pem c.pem' EXIT
C=$(openssl rand -hex 24 | tr -d '\r\n')
printf '%s' "$C" > contrasena.txt
openssl req -x509 -newkey rsa:4096 -sha256 -days 12000 -nodes -subj "/CN=Bisel" -keyout k.pem -out c.pem 2> error.txt || { cat error.txt; exit 1; }
rm -f error.txt
openssl pkcs12 -export -name bisel -inkey k.pem -in c.pem -passout file:contrasena.txt -out bisel.p12
openssl base64 -A -in bisel.p12 > bisel.p12.txt
echo "Clave creada en $D"
echo "  bisel.p12.txt    su contenido va en el secreto BISEL_KEYSTORE_BASE64"
echo "  contrasena.txt   su contenido va en el secreto BISEL_KEYSTORE_PASSWORD"
echo "Guarda una copia de la carpeta en un sitio seguro. Si la pierdes, no podrás publicar actualizaciones."
