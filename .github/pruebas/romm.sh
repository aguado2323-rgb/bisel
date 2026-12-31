#!/usr/bin/env bash
# Monta un RomM de verdad con tres juegos vacíos y un usuario de prueba.
set -e
B=/tmp/romm; mkdir -p $B/library/roms/{psp,gba,"ps2/Dos discos","switch/Dr. Carpeta"} $B/assets $B/config $B/resources
head -c 2048 /dev/zero > "$B/library/roms/psp/Orbita.iso"
mkdir -p $B/library/roms/ps3; echo iso > "$B/library/roms/ps3/Portal 2.iso"
head -c 6000000 /dev/urandom > "$B/library/roms/gba/Cometa.gba"
echo uno > "$B/library/roms/ps2/Dos discos/Dos discos (Disc 1).chd"; echo dos > "$B/library/roms/ps2/Dos discos/Dos discos (Disc 2).chd"
echo nsp > "$B/library/roms/switch/Dr. Carpeta/Dr. Carpeta.nsp"
chmod -R 777 $B
docker network create bisel >/dev/null
docker run -d --name romm-db --network bisel -e MARIADB_ROOT_PASSWORD=raiz -e MARIADB_DATABASE=romm -e MARIADB_USER=romm-user -e MARIADB_PASSWORD=romm mariadb:11 >/dev/null
for n in $(seq 1 40); do docker exec romm-db healthcheck.sh --connect --innodb_initialized >/dev/null 2>&1 && break; sleep 2; done
docker run -d --name romm --network bisel -p 8080:8080 -e DB_HOST=romm-db -e DB_NAME=romm -e DB_USER=romm-user -e DB_PASSWD=romm -e ROMM_AUTH_SECRET_KEY=$(openssl rand -hex 32) \
  -v $B/library:/romm/library -v $B/assets:/romm/assets -v $B/config:/romm/config -v $B/resources:/romm/resources rommapp/romm:latest >/dev/null
U=http://localhost:8080
for n in $(seq 1 60); do curl -sf $U/api/heartbeat >/dev/null && break; sleep 3; done
curl -s -c /tmp/galletas $U/api/heartbeat | python3 -c "import json,sys; print('RomM', json.load(sys.stdin)['SYSTEM']['VERSION'])"
C=$(awk '/romm_csrftoken/{print $7}' /tmp/galletas)
curl -s -o /dev/null -w 'usuario %{http_code}\n' -b /tmp/galletas -H "x-csrftoken: $C" -H 'Content-Type: application/json' -d '{"username":"admin","email":"a@bisel.test","password":"Bisel-1234","role":"admin"}' $U/api/users
curl -s -u admin:Bisel-1234 -X POST -H 'Content-Type: application/json' -d '{}' -w '\nbusqueda %{http_code}\n' $U/api/tasks/scan | tail -2 | cut -c1-200
for n in $(seq 1 40); do T=$(curl -s -u admin:Bisel-1234 "$U/api/roms?limit=10" | python3 -c "import json,sys; print(json.load(sys.stdin).get('total',0))" 2>/dev/null || echo 0); [ "$T" = 5 ] && break; sleep 3; done
echo "juegos en RomM: $T"
[ "$T" = 5 ] || { docker logs romm 2>&1 | tail -40; exit 1; }
# Y una carpeta compartida con los mismos juegos
docker run -d --name samba -p 445:445 -v $B/library/roms:/juegos:ro dperson/samba -u 'jugador;clave-1' -s 'juegos;/juegos;yes;yes;no;jugador' >/dev/null && sleep 3 && docker ps --format '{{.Names}} {{.Status}}'
# Otros dos servidores con la misma ruta y otro contenido: cambiar de uno a otro no puede mezclar nada
for s in A B; do
  mkdir -p /tmp/smb$s/PSP; head -c 150000000 /dev/urandom > /tmp/smb$s/PSP/Juego.iso; echo "solo $s" > /tmp/smb$s/PSP/Solo$s.iso; chmod -R 777 /tmp/smb$s
  sha1sum /tmp/smb$s/PSP/Juego.iso | cut -d' ' -f1 > /tmp/smb$s.sha1
  docker run -d --name samba$s -v /tmp/smb$s:/juegos:ro dperson/samba -u 'jugador;clave-1' -s 'juegos;/juegos;yes;yes;no;jugador' >/dev/null
  docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' samba$s > /tmp/smb$s.ip; echo "samba$s en $(cat /tmp/smb$s.ip)"
done; sleep 3
