<picture><source media="(prefers-color-scheme: dark)" srcset="docs/logo-oscuro.svg"><img src="docs/logo.svg" alt="Bisel" height="72"></picture>

[Español](README.md) · English

A launcher for Android handheld consoles, made for the AYN Thor (two screens) and the AYN Odin 3 Portal (one). Everything works with the controller; you never have to touch the screen. The interface follows the console's language, Spanish or English.

![Bisel home: what you played last and your consoles](docs/inicio.webp)

## Install

1. Download the APK from the [latest release](../../releases/latest). Later versions install from Settings, System, Update Bisel.
2. Open it and follow the setup: file access, ROMs folder, RomM, emulators, style and accounts. You can skip any step and change it later.
3. Set it as Home in the second-to-last step. On the Thor this is what makes both screens start together.

For now only the test build is published. It is signed with a public key (`app/pruebas.jks`) and uses its own package name, `com.bisel.launcher.pruebas`.

## Buttons

| Button | What it does |
|---|---|
| A, B | Open and go back. In Continue playing, A plays right away |
| Start | Quick menu. Held, it plays, or resumes the last game of that console |
| Select | Swaps the screens. With one screen, quick menu |
| Y | Options for the game, console or app |
| X | Favorite. On a console, suggests a game |
| L1, R1 | Change section; on a game page, game; inside a console on the small screen, console |
| L2, R2 | Filters inside a console |
| Right stick | Page up and down; left and right jump by letter |

## What it does

- **Library.** One category per console from your folder names, grouped discs, search, and copying from network folders. Installed Android games are a category of their own.
- **RomM.** Shows the games on your server, downloads them, and syncs saves.
- **Artwork and data.** Covers, heroes, logos and icons for games and consoles from RomM, SteamGridDB, ScreenScraper, IGDB, Libretro, Steam and Wikimedia Commons, or your own files. It also reads ES-DE media, Cocoon themes and iiSU packs.
- **PC, Streaming and PS5.** Opens games in GameNative, DroidDeck or GameHub, streams from your PC with Nightjar, Artemis or Moonlight, and from your PS5 with PXPlay.
- **Emulators.** On first run, mark the emulators and apps you want and Bisel installs them one after another, from each project's own releases. It keeps them up to date too. Your own app list loads from an Obtainium-style JSON file.
- **While playing.** A performance overlay you can move, adjust and hide in the game, and a companion panel on the second screen with manuals, notes and achievements.
- **RetroAchievements**, play time, and game suggestions.
- **Looks.** Fourteen themes inspired by games and consoles, each with a wallpaper per screen, five layouts, interface size per screen, OLED black or light, accent colors, transitions, still or animated wallpapers (a different one on each screen), covers or list, rows and columns.

## Build

GitHub Actions compiles every change. The full documentation is in the [Spanish README](README.md).

## License

GPL-3.0. Emulator launch data was checked against [Argosy](https://github.com/rommapp/argosy-launcher) (GPL-3.0). Download addresses and filters come from the [Obtainium Emulation Pack](https://github.com/RJNY/Obtainium-Emulation-Pack) by RJNY and contributors (public domain, Unlicense).
