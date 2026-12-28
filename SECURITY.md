# Security

[En español](#en-español)

## Report a problem

If **Report a vulnerability** appears in this repository's [Security tab](../../security), use it: only the maintainer sees the report. If it doesn't, [open an issue](../../issues/new) that says you have found a security problem, without the details, and we will agree on a private way to share them. Never paste passwords, keys or tokens in an issue.

Only the latest release gets fixes.

## What Bisel stores

- Passwords, keys and tokens for the services you connect: RomM, RetroAchievements, SteamGridDB, IGDB, ScreenScraper, Sketchfab, Samba shares and Sunshine or Apollo. They are encrypted with AES-GCM, using a key held in the Android Keystore, and are left out of Android backups and of the settings copy.
- Your library, play time, settings and artwork stay on the console, unless you turn on sharing with your own RomM server.

## What Bisel sends

| To | What | When |
|---|---|---|
| Artwork and data sources | Game titles, sometimes file names and sizes, and your key if the source needs one | Looking for artwork and data |
| Your RomM server | Your login, and saves, favourites and play time if you turn that on | While connected |
| GitHub and the emulator projects | An ordinary request for the latest version | Looking for updates |
| Your PC or PS5 | Whether it is on, the signal to wake it and the request to open a game | In PC, Streaming and PS5 |

There is no Bisel server, no analytics, no ads and no crash reporting. The reason for the last crash stays on the console.

## Things to know

- **File access.** Bisel asks for all files, to find ROMs and saves.
- **Installing apps.** It downloads emulators from each project. It checks the package name, and Android checks that updates have the same signature. Bisel does not audit those apps.
- **AYN service.** On AYN consoles Bisel uses the manufacturer's service, which runs commands with elevated privileges, for performance, fan, screenshots, pausing and, as an experimental option, saves inside `Android/data`.
- **Plain http.** If your RomM server uses `http`, your login travels unencrypted. Bisel accepts it for home addresses, when you type `http://`, or when you accept it after a warning, and it never switches from `https` to `http` on its own.
- **Typing from your phone** opens a temporary `http` page on your local network. You can turn it off in Settings, Screens and controls.
- **Sunshine and Apollo** certificates are remembered the first time. If one changes, Bisel asks.
- **Built with AI.** Most of the code was written with Claude and Codex. It has had no independent audit.

## En español

Si en la pestaña [Security](../../security) aparece **Report a vulnerability**, úsalo: solo lo ve quien mantiene Bisel. Si no aparece, [abre un aviso](../../issues/new) diciendo que has encontrado un problema de seguridad, sin los detalles, y acordamos cómo pasarlos en privado. No pegues nunca contraseñas ni claves. Solo se corrige la última versión.

- **Qué guarda:** las contraseñas y claves de los servicios que conectes, cifradas con AES-GCM y una clave del Android Keystore. No entran en las copias de Android ni en la copia de los ajustes. La biblioteca, el tiempo jugado y las imágenes se quedan en la consola, salvo que actives compartirlos con tu RomM.
- **Qué envía:** los títulos de los juegos, y a veces el nombre y el tamaño de los archivos, a los sitios de imágenes y datos; tus partidas a tu RomM, si lo activas; y la consulta de versiones nuevas a GitHub y a cada proyecto. No hay servidor de Bisel, ni estadísticas, ni anuncios, ni envío de fallos.
- **Emuladores:** Bisel comprueba el nombre del paquete y Android, la firma de las actualizaciones. No revisa esas apps por dentro.
- **Consolas AYN:** usa el servicio del fabricante, que ejecuta órdenes con permisos elevados.
- **Sin cifrar:** RomM por `http` y la página para escribir desde el móvil. Bisel no pasa nunca de `https` a `http` por su cuenta.
- **Hecho con IA:** Claude y Codex han escrito la mayor parte del código. No ha pasado una auditoría independiente.
