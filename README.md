<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/logo-oscuro.svg"><img src="docs/logo.svg" alt="Bisel" height="72"></picture></p>

<p align="center"><b>Your whole game library, on one screen or two.</b><br>
A free, open source launcher for Android handhelds, designed around the AYN Thor and the AYN Odin 3 Portal.</p>

<p align="center"><b>English</b> · <a href="README.es.md">Español</a></p>

<p align="center"><a href="../../releases/latest">Download</a> · <a href="#features">Features</a> · <a href="#controls">Controls</a> · <a href="#compatibility">Compatibility</a> · <a href="#security-and-privacy">Security and privacy</a> · <a href="#credits">Credits</a></p>

<p align="center"><img src="docs/img/two-screens.gif" width="560" alt="Bisel on two screens: browsing recent games, opening a console and a game, and swapping screens with Select"></p>

<p align="center"><sub>Real Bisel screens, rendered from the app's own code. The console is a drawing and every game is invented.</sub></p>

Bisel gathers your ROMs, Android games, [RomM](https://romm.app) catalogue, PC games and streaming in one place. You can do everything with the gamepad. It has no ads, no analytics and no Bisel account, and **it includes no games, BIOS files or emulators**.

## Install

You need Android 13 or later.

1. Download the APK from the [latest release](../../releases/latest). After that, Bisel updates itself from Settings, System, Update Bisel.
2. Open it and follow the setup: file access, ROMs folder, RomM, emulators, style and accounts. You can skip any step and change it later.
3. Set Bisel as your home app if you want the console to start there. On the Thor this is what makes both screens start together.

Releases are called `com.bisel.launcher` and are signed with a private key. Earlier builds were a test edition, `com.bisel.launcher.pruebas`, signed with a public key. If you have that one, [move to the new app](docs/FIRMA.md#pasar-de-la-edición-de-pruebas) (in Spanish).

## One screen or two

**Two screens.** Artwork on top and lists below, or the full menu on top and the art and data you choose below. Select swaps the screens, and each game can open on whichever one you want.

![Eight of the two-screen formats](docs/img/formats-two-screens.webp)

**One screen.** Nine formats, from a full-screen hero to three plain columns. Most have their own options.

<p align="center"><img src="docs/img/one-screen.gif" width="720" alt="The nine one-screen formats in motion on a drawing of the AYN Odin 3 Portal: Signature, Immersive, Showcase, Shelves, Carousel, Poster, Panoramic, Display case and Index"></p>

![The nine one-screen formats](docs/img/formats-one-screen.webp)

The console page changes with the format too:

![The four console pages: artwork, covers, list and wide](docs/img/console-one-screen.webp)

<p align="center"><sub>Drawn after the AYN Odin 3 Portal, to its published size and screen. Bisel is not affiliated with AYN.</sub></p>

## Features

### Library

- **One category per console**, taken from your folder names (`ps2`, `switch`, `3ds`…). Discs are grouped, and loose updates and DLC are left out.
- **A home of your own:** continue playing, consoles, favourites, not started and most played. You choose which rows appear.
- **Search** by title or initials, jump by letter, and filter by played, favourites or not started.
- **Android games as another console**, with cover, favourites and play time. Everything else goes to Apps.
- **Copy ROMs from a network folder** (Samba).
- **Suggest a game:** say how long you have and whether you want to start, continue or return to something, and Bisel picks.
- **Your time:** what you played each day and for how long.

### RomM and saves

- See the games on your RomM server next to the local ones, and download them when you want.
- Connect by approving the device on your phone with a QR code, with a key or a code, or with your username and password.
- **Save sync:** Bisel can upload a game's save when you finish and bring it to another console. If the server has a newer one, it asks. Before replacing a save it keeps a copy of yours.

### Artwork and game data

- Description, studio, genre, players, date, rating, age, series and length. Without any account they come from Wikipedia, Wikidata and Libretro.
- Covers, backgrounds, logos and icons for games, consoles and apps, from RomM, SteamGridDB, ScreenScraper, IGDB, Libretro, Steam, RetroAchievements, Wikimedia Commons or your own files. It also reads what ES-DE already downloaded.
- **3D consoles:** use your own `.glb` model or find one on Sketchfab. Its author and licence are shown.
- Reads Cocoon themes and iiSU packs.

### While you play

- **Overlay** with the figures you choose: frame rate, 1 % low, frame times, processor and graphics load and temperature, memory, battery, power draw, fan and network.
- **Companion panel on the other screen:** those figures, volume, console controls, achievements, the manual and your notes.
- **Manuals and guides** in PDF or text. Bisel remembers your page.
- **RetroAchievements:** progress and what you still have to unlock.
- **Performance and fan** profiles per game, pause and a screenshot of both screens, on AYN consoles.

### PC, streaming and PS5

- **PC games on the console** through GameNative, DroidDeck or GameHub. Bisel finds the game on Steam by name, and you never give it your Steam login.
- **Streaming from your PC** with Nightjar, Artemis or Moonlight. Bisel shows whether the PC is on and can wake it.
- **PS5** remote play through PXPlay.

### Emulators

- Installs and updates emulators from where each project publishes them: GitHub, GitLab, Codeberg, F-Droid, IzzyOnDroid, websites and direct APKs.
- You can hold a version, wait a few days before updating, and load or share app lists in Obtainium's format.

### Make it yours

<p align="center"><img src="docs/img/themes.gif" width="640" alt="The default look and the fourteen themes, one after another"></p>

- Fourteen themes inspired by games and consoles, in dark or light, with a wallpaper for each screen.
- Accent and selection colours, fonts, text and interface size, corners, rows and columns.
- Wallpaper: plain, animated, the game's art, or your own picture, GIF or video.
- Motion, sound and vibration, with four profiles and a switch for each part.
- Save your style to a file and take it to another console.
- In English and Spanish.

![Game page, quick menu, appearance, motion and sound, emulators and search](docs/img/screens.webp)

### Looking after the console

- **Power check:** leave the console alone for a minute and Bisel tells you what is keeping it busy.
- **Activity:** downloads, artwork, installs and updates in one list, and they carry on while you play.
- **Lower screen volume** on the Thor, which Android keeps separate.
- If Bisel closes three times in a row on start, it opens without wallpaper or 3D so you can undo the cause.

## Controls

| Button | What it does |
|---|---|
| A, B | Open and go back. In Continue playing, A starts the game |
| Start | Quick menu: volume, brightness, performance and activity. Hold it to play |
| Select | Swaps the screens. With one screen, opens the quick menu |
| X | Favourite. On a console, suggests a game |
| Y | Options for the game, console or app |
| L1, R1 | Previous and next section, or game on a game's page |
| L2, R2 | Filter inside a console, or jump by letter |
| Right stick | Page up and down, and jump by letter |

The bottom line always shows what each button does at that moment.

## Compatibility

Bisel is tested on the AYN Thor and the Odin 3 Portal. It should run on other Android 13+ handhelds, without the AYN-only features. These are the apps it knows how to open:

<details><summary><b>Emulators by system</b></summary>

| System | Apps |
|---|---|
| Switch | Eden, Asterwake, Peanuts Native, Citron |
| Switch 2 | Asterwake |
| PlayStation | ARMSX1, DuckStation, RetroArch |
| PlayStation 2 | ARMSX2 |
| PlayStation 3 | ARMSX3 |
| PSP | PPSSPP, RetroArch |
| Nintendo 3DS | Azahar |
| Nintendo DS | WatermelonDS, melonDS, RetroArch |
| GameCube, Wii | Dolphin |
| Wii U | Cemu |
| Nintendo 64 | M64Plus FZ, RetroArch |
| Dreamcast | Flycast, RetroArch |
| GB, GBC, GBA, NES, SNES | RetroArch |
| Saturn, Mega Drive, Master System, Game Gear, arcade | RetroArch |
| PC | GameNative, DroidDeck, GameHub |
| Streaming | Nightjar, Artemis, Moonlight |

The list lives in [`emuladores.json`](app/src/main/assets/emuladores.json).

</details>

### Known limitations

- **AYN-only features.** Frame rate, graphics load, fan, performance, dual screenshots and pausing use a service that only AYN consoles have.
- **Android/data.** Eden, Peanuts, ARMSX3 and others keep saves in a folder Android won't let other apps read. On AYN consoles there is an experimental option that solves it.
- **DS and RetroArch** can save in several places. Play once from Bisel and save inside the game so it learns which one.
- **Shared memory cards.** ARMSX1 and ARMSX2 keep every game on one card, so Bisel does not sync it.
- **WatermelonDS and melonDS** only open ROMs from folders you have added in them.
- **ScreenScraper** needs a developer key as well as your account.
- **Switch covers** need RomM or a free SteamGridDB key.
- **PXPlay** can't open a specific PS5 game.

## Security and privacy

- **Accounts are optional.** Passwords and keys are encrypted with AES-GCM, using a key held in the Android Keystore. They are left out of Android backups and of Bisel's settings copy.
- **Each credential goes only to its own service.** There is no Bisel server.
- **What leaves the console:** game titles, and sometimes file names and sizes, to look for artwork and data. You can turn the automatic search off. Bisel also checks for updates.
- **Permissions:** all files, to find ROMs and saves; installing apps, to update emulators; showing over other apps, for the overlay. You can say no and lose only that feature.
- **On AYN consoles** Bisel uses the manufacturer's service, which runs commands with elevated privileges.
- **On your home network,** RomM over plain `http` and typing from your phone are not encrypted. Don't use them on public Wi-Fi.
- **No independent audit.** Back up your saves before turning sync on.

[SECURITY.md](SECURITY.md) has the full list, what is checked and how to report a problem.

## Questions

**Is it free?** Yes. The code is GPL-3.0, so you can read, change and share it.

**Do I need RomM or any account?** No. A folder of ROMs is enough.

**Does it change my ROMs?** No. Bisel only adds files when you download or copy games, or when you add a PC game.

**Something fails.** [Open an issue](../../issues/new/choose) with your console, the version and the steps. Settings, System, Last crash shows why Bisel closed.

## Build it

```sh
./gradlew :nucleo:test :samba:test :app:assemblePruebas
```

You need JDK 17 and the Android SDK 35. GitHub builds and publishes a version with each change on `main`, and a [virtual Android](.github/workflows/capturas.yml) runs the app with one and two screens against a real RomM and Samba. The internal docs are in Spanish: [architecture](docs/ARQUITECTURA.md), [design](DESIGN.md), [motion](docs/MOVIMIENTO.md) and [sound](docs/SONIDOS.md).

## Credits

**Made by** [aguado2323-rgb](https://github.com/aguado2323-rgb) with two AI assistants: **Claude**, from Anthropic, and **Codex**, from OpenAI. They wrote most of the code. Please bear that in mind before trusting it with an account.

**Languages:** Kotlin for the app, with Python and shell for tests and tools.

| What | Used for | Licence |
|---|---|---|
| [Jetpack Compose and AndroidX](https://developer.android.com/jetpack) | Interface | Apache 2.0 |
| [Kotlin, coroutines and serialization](https://github.com/Kotlin) | Language and data | Apache 2.0 |
| [Coil](https://github.com/coil-kt/coil) | Images | Apache 2.0 |
| [Filament](https://github.com/google/filament) | 3D consoles | Apache 2.0 |
| [smbj](https://github.com/hierynomus/smbj) | Samba folders | Apache 2.0 |
| [Bouncy Castle](https://www.bouncycastle.org) | Encryption used by smbj | MIT style |
| [Lucide](https://lucide.dev) | Menu icons | [ISC](licencias/Lucide-ISC.txt) |
| [Archivo](https://github.com/Omnibus-Type/Archivo) | Typeface | [OFL](licencias/Archivo-OFL.txt) |
| [RetroArch icons](https://github.com/libretro/retroarch-assets) | Console drawings | CC BY 4.0 |

**Data and images,** downloaded when needed: [libretro-database](https://github.com/libretro/libretro-database) and Libretro thumbnails, Wikipedia (CC BY-SA 4.0, shown with its source), Wikidata, Wikimedia Commons, SteamGridDB, ScreenScraper, IGDB, Steam, RetroAchievements and Sketchfab.

**Projects it learned from or works with:** [Argosy](https://github.com/rommapp/argosy-launcher) (GPL-3.0), used to check how each emulator is launched; [Better Dual-Screen Assistant](https://github.com/stormpanda/better-dual-screen-assistant), whose documentation explains the AYN settings (no code of theirs is used); [RomM](https://github.com/rommapp/romm), [Obtainium](https://github.com/ImranR98/Obtainium), ES-DE, Cocoon and iiSU.

Bisel is an independent project. It is not affiliated with AYN, Nintendo, Sony, Valve or any emulator. Names and trademarks belong to their owners and are used only to say what Bisel works with.

## Support Bisel

Bisel is free and will stay free. If you like it and want to chip in, you can [buy me a coffee on Ko-fi](https://ko-fi.com/aguado23). Nothing in the app depends on it.

## Licence

[GPL-3.0](LICENSE).
