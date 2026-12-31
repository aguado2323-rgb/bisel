<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/logo-oscuro.svg"><img src="docs/logo.svg" alt="Bisel" height="72"></picture></p>

<p align="center"><b>A launcher for your games, on one screen or two.</b><br>
Free and open source, for Android handhelds. Made with the AYN Thor and the AYN Odin 3 Portal in mind.</p>

<p align="center"><b>English</b> · <a href="README.es.md">Español</a></p>

<p align="center"><a href="../../releases/latest">Download</a> · <a href="#features">Features</a> · <a href="#controls">Controls</a> · <a href="#compatibility">Compatibility</a> · <a href="#security-and-privacy">Security and privacy</a> · <a href="#credits">Credits</a></p>

<p align="center"><img src="docs/img/two-screens.gif" width="560" alt="Bisel on two screens: browsing recent games, opening a console and a game, and swapping screens with Select"></p>

<p align="center"><sub>Real Bisel screens, rendered from the app's own code. The consoles are drawings and every game is invented.</sub></p>

Bisel puts your ROMs, Android games, [RomM](https://romm.app) catalogue, PC games and streaming in one place, and you can use all of it with the gamepad. It has no ads or analytics, and there is no Bisel account. **It includes no games, BIOS files or emulators.**

It can also help you set up a console from scratch. During the first setup, Bisel suggests an emulator for each console you have games for, downloads each one from its own project and installs them one after another. You can swap any of them or mark more in the full list. Android asks you to confirm each install.

This is a personal project and still an early version. If you try it, I'd be happy to [hear what you think](../../issues/new/choose), good or bad.

## Install

You need Android 13 or later.

1. Download the APK from the [latest release](../../releases/latest). After that, Bisel updates itself from Settings, System, Update Bisel.
2. Open it and follow the five-step setup: your games, what you use (PC, streaming, PS5) and the recommended emulators. You can skip any step and change it later.
3. Set Bisel as your home app if you want the console to start there. On the Thor this is what makes both screens start together.

Releases are called `com.bisel.launcher` and are signed with a private key. Earlier builds were a test edition, `com.bisel.launcher.pruebas`, signed with a public key. If you have that one, [move to the new app](docs/FIRMA.md#pasar-de-la-edición-de-pruebas) (in Spanish).

## One screen or two

With two screens, you can have the artwork on top and lists below, or the full menu on top and the art and data you choose below. Select swaps the screens, and each game can open on whichever one you want.

![Eight of the two-screen formats](docs/img/formats-two-screens.webp)

With one screen there are nine formats. Some fill the screen with the game's art and others are plain lists. Most have their own options.

<p align="center"><img src="docs/img/one-screen.gif" width="720" alt="The nine one-screen formats in motion on a drawing of the AYN Odin 3 Portal: Signature, Immersive, Showcase, Shelves, Carousel, Poster, Panoramic, Display case and Index"></p>

![The nine one-screen formats](docs/img/formats-one-screen.webp)

The console page changes with the format too:

![The four console pages: artwork, covers, list and wide](docs/img/console-one-screen.webp)

<p align="center"><sub>Drawn after the AYN Odin 3 Portal, with every screen as Bisel shows it. Bisel is not affiliated with AYN.</sub></p>

## Features

### Library

- Each console gets its own category, taken from your folder names (`ps2`, `switch`, `3ds`…). Discs are grouped, and loose updates and DLC are left out.
- You choose which rows appear on the home screen: continue playing, consoles, favourites, not started and most played.
- You can search by title or initials, jump by letter, and filter by played, favourites or not started.
- Android games sit in a console of their own, with cover, favourites and play time. Everything else goes to Apps.
- You can copy ROMs from a network folder (Samba).
- If you can't decide, say how long you have and whether you want to start, continue or return to something, and Bisel picks a game.
- My time shows how long you played over the last week, month or year, on which days and which games.

### RomM and saves

- The games on your RomM server show up next to the local ones, and you download them when you want.
- To connect, you can approve the device on your phone with a QR code, use a key or a code, or type your username and password.
- Bisel can upload a game's save when you finish and bring it to another console. If the server has a newer one, it asks. Before replacing a save it keeps a copy of yours.

### Artwork and game data

- Games show their description, studio, genre, players, date, rating, age, series and length. Games in your RomM show the HowLongToBeat times (story, with extras and 100%), and IGDB has its own. Without any account this comes from Wikipedia, Wikidata and Libretro.
- Covers, backgrounds, logos and icons for games, consoles and apps can come from RomM, SteamGridDB, ScreenScraper, IGDB, Libretro, Steam, RetroAchievements, Wikimedia Commons or your own files. It also reads what ES-DE already downloaded.
- Consoles can be 3D models: use your own `.glb` or find one on Sketchfab. Its author and licence are shown.
- It reads Cocoon themes and iiSU packs.

### While you play

- An overlay with the figures you choose: frame rate, 1 % low, frame times, processor and graphics load and temperature, memory, battery, power draw, fan and network.
- A panel on the other screen with those figures, volume, console controls, achievements, the manual and your notes.
- Manuals and guides in PDF or text. Bisel looks for the manual in your RomM, ScreenScraper, Nintendo and the Internet Archive, and remembers your page. You can also look for a guide on GameFAQs without leaving Bisel, read just its text and keep it with the game.
- Your RetroAchievements progress and what you still have to unlock.
- On AYN consoles, performance and fan profiles per game, pause, and a screenshot of both screens.

### PC, streaming and PS5

- Play PC games on the console through GameNative, DroidDeck or GameHub. Bisel finds the game on Steam by name, and you never give it your Steam login.
- Stream from your PC with Nightjar, Artemis or Moonlight. Bisel shows whether the PC is on and can wake it.
- Play your PS5 remotely through PXPlay.

### Emulators

- During the first setup, or later from Settings, Emulators and apps, you can mark the emulators and apps you want, from a list of about 75, and install them in one go.
- Installs and updates come from where each project publishes them: GitHub, GitLab, Codeberg, F-Droid, IzzyOnDroid, websites and direct APKs.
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

- Leave the console alone for a minute and the power check tells you what is keeping it busy.
- Downloads, artwork, installs and updates are in one list, Activity, and carry on while you play.
- On the Thor you can change the lower screen's volume, which Android keeps separate.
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

I use Bisel on my own AYN Thor. The one-screen views are designed for the Odin 3 Portal and checked at its resolution, but not on the console itself yet: mine is still on its way. Bisel should run on other Android 13+ handhelds, without the AYN-only features. These are the apps it knows how to open:

<details><summary><b>Emulators by system</b></summary>

| System | Apps |
|---|---|
| Switch | Eden, Asterwake, Peanuts Native, Citron |
| Switch 2 | Asterwake |
| PlayStation | ARMSX1, DuckStation, RetroArch |
| PlayStation 2 | ARMSX2 |
| PlayStation 3 | ARMSX3 |
| Xbox 360 | XenDroid, aX360e |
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

- Frame rate, graphics load, fan, performance, dual screenshots and pausing use a service that only AYN consoles have.
- Eden, Peanuts, ARMSX3 and others keep saves in `Android/data`, a folder Android won't let other apps read. On AYN consoles there is an experimental option that solves it.
- DS emulators and RetroArch can save in several places. Play once from Bisel and save inside the game so it learns which one.
- ARMSX1 and ARMSX2 keep every game on one card, so Bisel does not sync it.
- WatermelonDS and melonDS only open ROMs from folders you have added in them.
- ScreenScraper needs a developer key as well as your account.
- Switch covers need RomM or a free SteamGridDB key.
- PXPlay can't open a specific PS5 game.

## Security and privacy

- **There has been no independent audit.** Back up your saves before turning sync on.
- Every account is optional. Passwords and keys are encrypted with AES-GCM, using a key held in the Android Keystore. They are left out of Android backups and of Bisel's settings copy.
- Each credential goes only to its own service. There is no Bisel server.
- To look for artwork and data, Bisel sends game titles, and sometimes file names and sizes. You can turn the automatic search off. It also checks for updates.
- It asks for access to all files, to find ROMs and saves; for permission to install apps, to update emulators; and to show over other apps, for the overlay. You can say no and lose only that feature.
- On AYN consoles it uses the manufacturer's service, which runs commands with elevated privileges.
- RomM over plain `http` and typing from your phone are not encrypted on your home network. Don't use them on public Wi-Fi.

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

**Made by** [aguado2323-rgb](https://github.com/aguado2323-rgb) with two AI assistants: **Claude**, from Anthropic, and **Codex**, from OpenAI. They wrote most of the code, so please bear that in mind before trusting it with an account.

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

**Data and images,** downloaded when needed: [libretro-database](https://github.com/libretro/libretro-database) and Libretro thumbnails, Wikipedia (CC BY-SA 4.0, shown with its source), Wikidata, Wikimedia Commons, SteamGridDB, ScreenScraper, IGDB, Steam, RetroAchievements, Sketchfab Nintendo and the Internet Archive (manuals).

**Projects it learned from or works with:** [Argosy](https://github.com/rommapp/argosy-launcher) (GPL-3.0), used to check how each emulator is launched; [Better Dual-Screen Assistant](https://github.com/stormpanda/better-dual-screen-assistant), whose documentation explains the AYN settings (no code of theirs is used); [Obtainium Emulation Pack](https://github.com/RJNY/Obtainium-Emulation-Pack), by RJNY and contributors (public domain, Unlicense), where the download addresses and filters for the emulators and apps come from; [Obtainium](https://github.com/ImranR98/Obtainium), whose list format Bisel uses; [RomM](https://github.com/rommapp/romm), ES-DE, Cocoon and iiSU.

Bisel is an independent project. It is not affiliated with AYN, Nintendo, Sony, Valve or any emulator. Names and trademarks belong to their owners and are used only to say what Bisel works with.

## Support Bisel

Bisel is free and will stay free. If you enjoy it and feel like chipping in, you can [buy me a coffee on Ko-fi](https://ko-fi.com/aguado23). Nothing in the app depends on it.

## Licence

[GPL-3.0](LICENSE).
