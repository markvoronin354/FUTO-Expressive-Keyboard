# Ultimate Keyboard

A personal, unofficial fork of [FUTO Keyboard](https://github.com/futo-org/android-keyboard) that adds the
look and customization of [Expressive Keyboard](https://github.com/kotlalipopus/Expressive-Keyboard).
FUTO's typing engine is unchanged: dictionaries, language model, swipe typing, autocorrect and offline voice input.

**This is a modified version of FUTO Keyboard.** It is not made, endorsed or supported by FUTO or by the
authors of Expressive Keyboard. For the official keyboard, see [keyboard.futo.tech](https://keyboard.futo.tech/).

The work is on the [`expressive-merge`](https://github.com/markvoronin354/FUTO-Expressive-Keyboard/tree/expressive-merge)
branch.

## What's added

**Look**
- Designs: Expressive, Material 3, Liquid Glass, Classic, Neon, Neumorphism, Samsung-like, Nothing-like and Pixel Blocks
- Any theme color for the Material You themes
- Expressive key shapes, accent shapes, press and popup animations
- Key fonts, including imported `.ttf` and `.otf` files
- A photo behind the keys, with dim, blur and key opacity

**Top bar and editing**
- Expressive suggestion chips and toolbar
- Paste offer for copied text, with passwords masked
- Swipe down on the suggestion bar to hide the keyboard
- Home, End, Select All and Cut in the text editing panel

**Panels**
- Emoji picture styles: Twemoji, Noto, Blob and OpenMoji
- Restyled clipboard history
- GIF search (online, see [Privacy](#privacy))
- Translator (online, see [Privacy](#privacy))

**Typing feel and layout**
- Haptic feels and five key sound styles
- Space bar width, gap between keys, space between rows and key corner roundness
- Your own long-press symbols for each key

**Settings**
- Material 3 Expressive settings app, with a typing field to try changes as you make them
- A one-time step to pick your look

Expressive Keyboard's AI features, media controls and plugin system are not included.

## Privacy

Official FUTO Keyboard is built to stay offline. **This fork is different: it requests the `INTERNET`
permission** for two features. Typing, suggestions, swipe typing and voice input still run on your device.

| Feature | When it connects | What is sent | Where |
|---|---|---|---|
| Translator | While the translator panel is open, each time you pause typing in it or change the target language | The text in the translator panel and your IP address | Google Translate (unofficial endpoints); [MyMemory](https://mymemory.translated.net/) if those fail |
| GIFs with your own API key | When you open or search the GIF panel | Search words, your language or region, your API key and your IP address | [KLIPY](https://klipy.com/) or [GIPHY](https://giphy.com/) |
| GIFs without a key | When you open the GIF panel | Your IP address, by loading a small built-in set of GIFs | GIPHY |

- If you don't open these two panels, they don't connect to anything.
- No API key is included in the app. Keys you enter are left out of settings exports.
- Don't put passwords or other sensitive text into the translator.
- Crash reporting is disabled unless you build with your own `crashreporting.properties`.

## Building

There are no downloads for this fork; you build it yourself. You need Android Studio, the Android SDK
(API 35), NDK 28.2.13676358, Python 3 and [Git LFS](https://git-lfs.com/). Gradle uses JDK 21.

Install Git LFS **before** cloning (`brew install git-lfs` on macOS), then enable it once:
```
git lfs install
```

The swipe typing models are stored with it. Without Git LFS you get small placeholder files in their
place, and the build stops with an error saying so.

Then clone:
```
git clone --recursive -b expressive-merge https://github.com/markvoronin354/FUTO-Expressive-Keyboard.git
cd FUTO-Expressive-Keyboard
git branch master origin/master
```

The last command matters: the build counts commits on a local `master` branch to set the version code.

If you forgot `--recursive`, fetch the submodules with:
```
git submodule update --init --recursive
```

If you cloned before installing Git LFS, run `git lfs install` and then download the models:
```
git -C java/assets/futo-swipe lfs pull
```

Then open the project in Android Studio, or run:
```
./gradlew assembleUnstableDebug
```

Use the `unstable` variant. Its package name is `com.markvoronin.ultimatekeyboard.unstable`, so it installs
next to FUTO's own builds instead of conflicting with them. Android 7.0 or later is required.

Builds are signed with the shared development key in this repository, which is public. Use them for your own
testing, and don't treat that signature as proof of who built an APK.

More detail on how the features were ported is in [docs/EXPRESSIVE_PLAN.md](docs/EXPRESSIVE_PLAN.md).

## Supporting FUTO

The engine and almost everything underneath this fork is FUTO's work, and
FUTO Keyboard itself builds on [LatinIME](https://android.googlesource.com/platform/packages/inputmethods/LatinIME),
the Android Open-Source Keyboard. The in-app payment option goes to FUTO; if you use the keyboard, please
consider paying for it.

Please don't report problems with this fork to FUTO. Check first whether they also happen in the official app.

## License

Swipe typing is powered by FUTO Swipe technology. The model weights have their own license, the
[FUTO Model Weights License 1.0](https://huggingface.co/futo-org/futo-swipe), which requires this notice.

The code is licensed under the [FUTO Source First License 1.1](LICENSE.md). Among other limits, it allows
modification and distribution only for non-commercial purposes. Read it before reusing anything here.

Code and design taken from Expressive Keyboard are also covered by its MIT license, and the Pixelify Sans font
by the SIL Open Font License. See [NOTICE-EXPRESSIVE.md](NOTICE-EXPRESSIVE.md). Licenses for the emoji art and
other third-party components are listed on the app's Credits page.
