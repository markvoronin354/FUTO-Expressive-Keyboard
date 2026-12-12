# Expressive features in FUTO Keyboard: implementation plan

Living document. Update the status checkboxes and the [Progress log](#progress-log) as work lands.
Branch: `expressive-merge`.

## Goal

FUTO Keyboard with all of Expressive Keyboard's customisation and UI features, implemented natively
inside FUTO's architecture. FUTO's engine stays as is: native dictionaries, ggml language model and
training, swipe decoder, `InputLogic` autocorrect and Whisper voice input.

Source of the features: [Expressive Keyboard](https://github.com/kotlalipopus/Expressive-Keyboard)
(MIT), cloned locally at `~/StudioProjects/Expressive-Keyboard`. Kotlin sources are in
`app/src/main/java/com/expressive/keyboard/`; this doc refers to them as `EK:<File>.kt`.

## Decisions (settled, don't revisit without the user)

1. **FUTO is the base.** Starting from Expressive and swapping in FUTO's engine was considered and
   rejected: FUTO's `InputLogic` autocorrect behaviour can't be transplanted without most of FUTO's
   legacy stack.
2. **Native port, no translation layer.** Each Expressive feature is re-implemented inside FUTO's
   existing systems (themes, `BasicThemeProvider`, Actions, `UixManager`/`ActionBar`, settings
   pages). Expressive is a reference to copy code from. We are not hosting Expressive's `KeyboardRoot`
   behind an adapter.
3. **Merge with FUTO's existing features, don't duplicate them.** Where FUTO already has a feature
   (emoji, clipboard, themes, resizing, one-handed, long-press config, settings search/export), extend
   it with Expressive's extras and look instead of adding a second version.
4. **No AI features.** AI Fix / AI tools / Rambler (3.5) and media controls (3.6) are dropped (the user
   decided on 2026-12-05; an AI Fix implementation was built and removed again, see the log). The
   `INTERNET` permission stays: GIF search (3.3) and the translator (3.4) need it. Nothing may use the
   network in the background.
5. **Everything is behind a setting**, so FUTO's original look and behaviour can always be restored.
6. **Not ported:** Expressive's engine (`EK:WordPredictor.kt`, `EK:Dictionaries.kt`, the decoder in
   `EK:GlideTyping.kt`, `EK:VoiceActivity.kt`, `VoiceInput` in `EK:KeyboardState.kt`,
   `EK:LearnedBackup.kt`, `EK:DynamicZones.kt`), its CJK input (`EK:Cjk.kt`; FUTO has Mozc/RIME),
   other script input helpers (`EK:MyanmarInput.kt`, `EK:Ethiopic.kt`, Hangul/Telex in
   `EK:Languages.kt`), its language and layout definitions (`EK:Languages.kt`, `EK:KeyboardData.kt`
   layouts, `EK:LayoutEditor.kt`; FUTO has its own layouts and custom layouts), its system subtypes
   (`EK:Subtypes.kt`) and its self-updater (`EK:Updater.kt`).

## Conventions

- New FUTO-side code that comes from Expressive keeps a header comment naming the source:
  `Ported from Expressive Keyboard (MIT), EK:<File>.kt`.
- Attribution: `NOTICE-EXPRESSIVE.md` (FUTO license notice that this is a modified version, plus
  Expressive's MIT text). Also credit it on FUTO's Credits page (`uix/settings/pages/Credits.kt`) in
  phase 5.
- New user-facing strings go in `java/res/values/strings-uix.xml` (English). Expressive's strings are
  Russian, translated through `tr()`; translate them when porting.
- Settings use FUTO's `SettingsKey` + DataStore (`getSetting`, `useDataStoreValue`,
  `SettingToggleDataStore`), not Expressive's `KeyboardPrefs`/`SharedPreferences`.
- Theme changes that affect key drawing must be added to the settings flow in `LatinIME.kt` that
  calls `updateDrawableProvider` (see `ExpressiveKeysSetting`).
- Code under `org.futo.inputmethod.*` must not be renamed or moved: native code registers JNI
  methods against those class names.

## Build, install and test

- No Java on the shell PATH. Build with Android Studio's Gradle tooling (the IDE's `gradle_build`
  and `gradle_sync`), not `./gradlew`.
- Fast compile check: `compileUnstableDebugKotlin compileUnstableDebugJavaWithJavac`.
- Install: `installUnstableDebug`. The `unstable` flavor installs side by side as
  `com.markvoronin.ultimatekeyboard.unstable`. The first build compiles the native engine and takes
  several minutes.
- App identity: the app is "Ultimate Keyboard", `applicationId` `com.markvoronin.ultimatekeyboard`.
  Namespace and code packages stay `org.futo.inputmethod.*`. Translated `strings-appname.xml` files are
  excluded in `build.gradle` so every language shows our name.
- Test device: the user's Galaxy (adb serial `R3GL2041YQJ`). **Never change the user's default
  keyboard or uninstall apps without asking.** Launching the settings activity and reading logcat is
  fine.
- After each phase: build, install, check logcat for crashes, ask the user to try it, commit.

## Branches and staying in step with FUTO

- Remotes: `origin` is our fork (`github.com/markvoronin354/FUTO-Expressive-Keyboard`), `upstream` is
  FUTO's repo (`https://gitlab.futo.org/keyboard/latinime.git`).
- `master` is a clean mirror of FUTO's `master`. **Never commit to it.** It only ever moves by
  fast-forwarding to `upstream/master`, so it can't conflict.
- `expressive-merge` is the product branch. All Expressive work happens here (or on branches cut from
  it and merged back).
- Receiving new FUTO commits, whenever FUTO has released something:

  ```bash
  git fetch upstream
  git checkout master
  git merge --ff-only upstream/master      # mirror moves forward
  git push origin master
  git checkout expressive-merge
  git merge master                         # FUTO's commits come into our branch
  # resolve conflicts, then build: compileUnstableDebugKotlin compileUnstableDebugJavaWithJavac
  git push origin expressive-merge
  ```

- Use `merge`, not `rebase`, on `expressive-merge`: it is pushed, and rebasing would need a force-push.
- Merge often. Small, frequent merges keep conflicts small. The likeliest conflict spots are the files
  we changed most: `uix/settings/pages/Typing.kt`, `uix/settings/Components.kt`,
  `java/res/values/strings-uix.xml`, `SettingsNavigator.kt`.
- A clean merge can still break the build (for example, FUTO renames something we call), so always
  compile before pushing.
- Don't open pull requests from `expressive-merge` into `master`: that would put our commits on the
  mirror. To offer something back to FUTO, cut a small branch from `master`, port only that change,
  and open a merge request against FUTO's repo.
- Pushing and merging into `master` need the user's go-ahead.

---

## Phase 0: clean up the branch

The branch currently contains an earlier experiment (commit `dd4a293cb`) that imported all of
Expressive as an `:expressive` library module for the abandoned adapter approach.

- [x] Remove `include ':expressive'` from `settings.gradle` and `implementation project(":expressive")`
      from `build.gradle`; delete the `expressive/` directory.
- [x] Revert app `minSdk` 26 → 24. Ported code must guard any API 26+ calls.
- [x] Keep `material3:1.5.0-alpha13`, `graphics-shapes` and `material-icons-core`; remove nothing from
      phase 1.
- [x] Build `compileUnstableDebugKotlin`, commit ("Remove :expressive module; port features natively").

## Phase 1: look and feel

Already done (commit `5e7dcaa43`):
- [x] `material3:1.5.0-alpha13`; `UixThemeWrapper` uses `MaterialExpressiveTheme` +
      `MotionScheme.expressive()` (`uix/theme/Theme.kt`).
- [x] `ExpressiveKeyDrawable` (corner radius as a fraction of the key's shorter side, morphs on
      press) and `KeyPressAnimator` (spring) in `uix/theme/ExpressiveKeys.kt`; animation driven from
      `keyboard/KeyboardView.java`.
- [x] Expressive palette in `BasicThemeProvider.makeExpressiveStyles`; "Expressive keys" toggle in
      `ThemePicker.kt` (`ExpressiveKeysSetting`, default on).
- [ ] **User hasn't checked it on the phone yet.** Get feedback before building more on top of it.

To do:
- [x] **1.1 Design presets.** Done: `uix/theme/presets/ExpressiveDesigns.kt` (Expressive, Material 3,
      Liquid Glass, Classic, Neon, Neumorphism, Samsung-like, Nothing-like, Pixel Blocks; follow system
      light/dark), "Designs" section at the top of `ThemePicker.kt`. The Minecraft skin is renamed "Pixel
      Blocks" (no game name or trademark). Follow-ups: theme previews still show FUTO's generic mini
      keyboard (render real skinned keys); per-skin options (e.g. Samsung blue Enter, Nothing red Enter,
      glass tint, pixel textures) not exposed yet.
      Source: `EK:Design.kt` (`DesignStyle`), the skins in
      `EK:app/src/main/assets/plugins` (builtin.material, builtin.liquid-glass, builtin.classic,
      builtin.neon, builtin.neumorph, builtin.minecraft, builtin.samsung, builtin.nothing),
      `EK:ThemeOptions.kt`. Target: new `ThemeOption`s in `uix/theme/presets/` (one file per design,
      light/dark variants where Expressive has them), shown as their own section in `ThemePicker.kt`.
      Each preset sets colours plus key style (shape fractions, corner cap, outline, material).
- [x] **1.2 Skin materials.** Done: `uix/theme/KeySkin.kt` (model, pattern tiles, background brush
      with orbs), `ExpressiveKeyDrawable` renders Solid/Outline/Neumorph/Bevel/pixel Bevel/Glass, gradients,
      patterns, solid/dotted/dashed borders, shadows (cached at rest, Android 9+), glow, press scale;
      `uix/theme/SkinStyles.kt` maps a skin to FUTO visual styles; `AdvancedThemeOptions.keySkin`.
      Not yet: dot-matrix labels and text shadow (needs key label drawing in `KeyboardView`), blurred
      backdrop/refraction behind glass (not planned), skins in custom/zip themes (TOML/JSON fields).
      Source: `EK:Skins.kt` (`SkinFill`, `SkinMaterial`, `KeyStyle`,
      `drawSkinKey`, `PatternTiles`, `Backdrop`), `EK:KeyPalette.kt`. Target: extend
      `ExpressiveKeyDrawable` (or add sibling drawables): gradients, outline/border, drop shadow, bevel
      (neumorph light+shadow), glow, glass (translucent fill, highlight, rim), pattern tiles. Carry
      the options through `AdvancedThemeOptions` so presets and custom themes can use them.
- [x] **1.3 Shape amount + MaterialShapes accents.** Done: `uix/theme/ExpressiveShapes.kt` (15 accent
      MaterialShapes, `ShapeAmountSetting` Full/Accents/None, `AccentShapeSetting`, path builder, Compose
      shape/background, `ExpressiveShapeDrawable`). Applied to the action bar's expand-actions and
      more-actions buttons (cookie button: squish + turn on press, spin on open) and, with "Lots of shapes",
      the key preview background. Settings on the theme page. Follow-up: emoji/clipboard tiles in phase 3.
      Source: `EK:ExpressiveShapes.kt`
      (`ExpressiveShapePreset`, `WavySpec`, `ShapeAmount`, `buildWavyPath`, `WavyShape`). Target:
      `uix/theme/` shapes file; setting FULL/ACCENTS/NONE; apply to accent surfaces (action bar
      buttons, key popups, emoji/clipboard tiles, the Enter key when FULL).
- [x] **1.4 Press/popup animation styles.** Done: `uix/theme/KeyAnimations.kt` (11 press animations +
      "From the design", popup Pop/Zoom/Slide/Fade/None/Classic, animation speed). Press animation
      transforms the whole key (plate + label) in `KeyboardView.onDrawKey` with per-style springs; popup
      style hooked into `KeyPreviewDrawParams.createShowUpAnimator`. Not yet: custom user animations
      (EK lets users build/import their own).
      Source: `EK:Animations.kt` (`Anims`), popup styles in
      `EK:KeyView.kt` (`PopupLayer`: POP/ZOOM/SLIDE/FADE, SHAPE/CIRCLE). Target: `KeyPressAnimator`
      (style + speed settings: morph, scale, jelly) and FUTO's key preview
      (`keyboard/internal/KeyPreviewView.java`, preview drawing in `MainKeyboardView`).
- [x] **1.5 Custom fonts.** Done: `uix/theme/KeyFonts.kt` (From the theme / System / Serif / Monospace /
      Condensed / Pixel / imported .ttf/.otf, letter weight). Applied on top of any theme via
      `KeyboardColorScheme.withUserFont` in `LatinIME.updateDrawableProvider`, so keys and suggestions both
      use it. Pixel Blocks uses Pixelify Sans (OFL, `java/res/font/pixelify.ttf`). Note: Expressive's
      "rounded" default font isn't in its repo assets, so it isn't offered.
      Source: `EK:FontRepository.kt` (import .ttf/.otf, built-in fonts,
      weight). Target: FUTO's key typeface (`DynamicThemeProvider.typefaceOverride` / theme font);
      settings UI on the theme page.
- [x] **1.6 Photo background.** Done: `uix/theme/KeyboardPhoto.kt`: a global photo behind the keys over
      any theme/design (dim, blur, fill/fit/stretch, zoom, vertical position) drawn by
      `UixManager.KeyboardBackground`, plus key opacity for skinned keys (accent keys stay opaque).
      Follow-up (phase 2): resolved — `actionBarColor()`, `expandedBarColor()`, `ActionSep`, and
      docked `ActionViewWithHeader` are transparent over `PhotoVersionSetting`.
      Source: `EK:KeyboardPhoto.kt`, `EK:UserPictures.kt`. FUTO already
      supports background images in custom themes (`CustomThemeBuilder.kt`, `ZipThemes.kt`); add
      Expressive's crop/dim/blur options and a quick "photo behind keys" entry point.
- [x] Settings: every item above has a toggle or picker on the theme page (Shapes, Photo, Key font,
      Animations sections below the theme grid). Phase 5 will reorganise these into proper pages.

## Phase 2: top bar and suggestions

- [x] **2.1 Expressive header.** Done: `uix/ActionBar.kt` (`ExpressiveHeaderSetting` toggle in
      `KeyboardSettingsMenu`, chip suggestions with spring corner morph & dynamic weights, `plainChips`
      & `headerButton` support on `KeyboardSkin` / `ExpressiveDesigns.kt`, pill toolbar with gradient
      fades, 2×2-to-× menu morph button, `AnimatedVisibility` expanded bar, `AnimatedContent` center
      mode swap, and transparent action bar / docked action header over photo backgrounds).
      Source: `EK:KeyboardHeader.kt` (`Toolbar`, chip suggestions,
      expanding toolbar, menu button morph). Target: `uix/ActionBar.kt` (suggestion strip, action
      buttons, expanded actions) and `UixManager.kt`. Keep FUTO's action registry
      (`uix/actions/Registry.kt`) and inline autofill; change look and motion.
- [x] **2.2 Paste offer.** Done: `uix/QuickClip.kt` + `UixManager.kt` + `LatinIME.kt` (live
      `ClipboardManager.OnPrimaryClipChangedListener` + `onWindowShown()` refresh, cache expiry fix,
      Expressive pill UI with dismiss button, fixed-length `"Paste password  ••••••••"` masking for
      sensitive clips, and collapsed `CompactQuickClipButton` beside suggestions once typing starts,
      configurable via `ClipboardCompactOfferSetting` in `ClipboardHistoryAction.kt`).
      Source: clip offer logic in `EK:KeyboardService.kt` (`syncClipboard`,
      `offerSecretClip`, `clipOffer*` in `EK:KeyboardState.kt`). Target: FUTO's existing
      `uix/QuickClip.kt`; add Expressive's collapsed state and sensitive (password) masking.
- [x] **2.3 Edit panel extras.** Done: `uix/actions/TextEditAction.kt` (Home / End keys respecting
      Shift+Ctrl, Select All, Cut, auto-clearing select mode on Cut/Copy/Paste, `LocalKeyboardScheme`
      colors, Expressive rounded corner morphing, faster 420ms→55ms repeat timing).
      Source: `editKey` in `EK:KeyboardService.kt`, select mode. Target:
      `uix/actions/TextEditAction.kt`.

## Phase 3: panels as FUTO Actions

`INTERNET` is already in `java/AndroidManifest.xml` (for GIFs and the translator). 3.5 and 3.6 are not
being built.

- [x] **3.1 Emoji.** Done: four picture styles (Twemoji, Noto, Blob, OpenMoji) from the sprite sheets in
      `java/assets/emoji` (about 14 MB, plus `emoji.txt` for the index), drawn by `EmojiView` via
      `uix/actions/emoji/EmojiStyles.kt`; the style is chosen on a settings page of the Emoji action
      (`EmojiStyleSetting`, default system font); art licenses in the credits (`License.CC_BY_4_0` added).
      Not done: styles outside the picker (suggestions, emoji tracker), custom emoji font file, Russian emoji
      search names, skin-tone tweaks (FUTO keeps its own). Source: `EK:Emoji.kt` (`EmojiCatalog`, `EmojiStyles`), emoji assets
      `EK:app/src/main/assets/emoji/{twemoji,noto,blob,openmoji}` (~14 MB), skin tones, search
      (English + Russian). Target: `uix/actions/EmojiAction.kt`, `uix/actions/emoji/`. Add a
      style picker; keep FUTO's emoji suggestions and tracker.
- [x] **3.2 Clipboard.** Done: FUTO already has everything Expressive has here (pinning, images, screenshots,
      search, retention, pinned on top), so only the look was ported: rounder tiles with a corner swell on
      press (`ClipboardEntryView`). Source: `EK:Clipboard.kt` (`ClipStore`, `ClipImages`), pinning, screenshot
      capture (`onScreenshot` in `EK:KeyboardService.kt`; needs `READ_MEDIA_IMAGES`). Target:
      `uix/actions/clipboard/ClipboardHistoryAction.kt`. Merge features; keep FUTO's storage.
- [x] **3.3 GIFs.** Done: `uix/gif/GifCatalog.kt` (KLIPY / GIPHY / built-in selection, Coil loader),
      `uix/actions/GifAction.kt` (categories, search in the title bar, endless grid, sends the GIF through
      `ClipboardProviderState` + `typeUri`, or the link when the app takes no GIFs); settings menu on the
      Actions page; Coil deps. The user's own KLIPY/GIPHY keys live in DataStore and are excluded from backups
      (`SettingsExporter`); no key is baked into the build. Source: `GifCatalog`/`GifImageLoader` in `EK:KeyboardData.kt`, GIF panel in
      `EK:Panels.kt`, commit via `commitGif` in `EK:KeyboardService.kt`. Needs Coil
      (`io.coil-kt:coil-compose`, `coil-gif`). API keys from `local.properties`
      (`KLIPY_API_KEY`, `GIPHY_API_KEY`) via `buildConfigField`, plus the user's own key in
      settings. Target: new `uix/actions/GifAction.kt`.
- [x] **3.4 Translator.** Done: `uix/translate/Translator.kt` (Google gtx -> Google dict extension ->
      MyMemory fallbacks, long text splitting, source-language guess from the keyboard languages, regional
      English spelling rules) and `uix/actions/TranslateAction.kt` (panel above the keyboard, live
      translation, target language picker, insert into the app via the base input connection). Not ported:
      cursor-in-preview taps (the panel uses a real text field), AI regional English. Source: `Translator` in `EK:KeyboardData.kt`, translator panel in
      `EK:Panels.kt`, `insertTranslation`/`setTranslatorCursor` in `EK:KeyboardService.kt`. Target:
      new `uix/actions/TranslateAction.kt`. Typing inside the panel should use FUTO's action-window
      text input (see `uix/actions/fonttyper` and `ActionTextEdit.kt` for prior art).

## Phase 4: feedback and layout extras

- [x] **4.1 Haptics.** Done: `latin/FeedbackStyles.kt` (`HapticFeel`: default / click / tick / heavy, stronger
      vibration on Space, Enter and Backspace, lightest tick for repeating keys) hooked into
      `AudioAndHapticFeedbackManager.java`; settings on the Typing page. Default keeps FUTO's behavior. Not
      ported: vibrate on release, per-key-type strength sliders. Source: `EK:HapticsEngine.kt` (patterns, per-key-type strength). Target:
      `latin/AudioAndHapticFeedbackManager.java` + typing settings page.
- [x] **4.2 Key sounds.** Done: five synthesized styles (soft, bubble, wood, mechanical, glass) in
      `FeedbackStyles.kt` (`KeySounds`, played through a SoundPool, letters vs Space/Enter/Backspace
      variants), picker with preview on the Typing page; FUTO's own volume and ringer-mode rules still apply.
      Not ported: custom sound file. Source: `EK:KeySounds.kt`. Target: same manager; sound pack picker.
- [x] **4.3 Layout options.** Done: Space bar width (50-130%, requested by the user; `LayoutEngine.applySpaceBarWidth`,
      part of `KeyboardId` so layouts rebuild; not used in split layouts) and Gap between keys (0-200% of FUTO's
      automatic gap, `KeyboardSizingCalculator.calculateGap`), both on the Keyboard settings page. FUTO's
      resizer already covers height, width, one-handed and floating. Also done at the user's request: Space between
      rows (0-300% of the vertical gap; `KeyboardId.mRowSpacingPercent`, `LayoutEngine.verticalGap`, Keyboard settings
      page) and Key corners (0-200%, `KeyCornerRoundnessSetting` multiplies the theme's `keyRoundness` in
      `BasicThemeProvider`, so it works with every theme and skin; Theme -> Shapes page). Original note: Compare `EK:SettingsTyping.kt` / `EK:MoreSettings.kt` sizing, spacing,
      width, one-handed and floating options against FUTO's (`uix/resizing/`,
      `uix/actions/KeyboardSizingActions.kt`). Port only what FUTO lacks.
- [x] **4.4 Long-press symbols editor.** Done: per-key custom symbols (`LongPressKeySettings.userVariants`, merged
      in `BaseKey.computeData`, editor page `CustomLongPress.kt` linked from the long-press page). FUTO's
      existing order/hints settings are unchanged. Source: `EK:LongPress.kt` (`UserVariants`). Compare with
      FUTO's `latin/settings/LongPressKeySettings.kt`; port missing parts.

## Phase 5: settings app and first-run setup

- [x] **5.1 Restyle settings.** Done: new `uix/settings/ExpressiveSettings.kt` (`SettingsGroup`, `SettingsCard` with
      corner swell on press, `ShapeBadge` with the user's accent shape, theme-derived card color).
      `Components.kt`: large header with tonal back button / small section labels, `SettingItem` as cards,
      switch with check thumb, slider with value pill, radio groups, `NavigationItem` shape badges,
      collapsible sections, pill text field, tip cards. `UserSettingsMenu.render` groups consecutive
      settings. Springy page transitions in `SettingsNavigator`, restyled Home. The theme page's
      Shapes / Photo / Font / Animations sections moved onto their own pages. Source: `EK:SettingsComponents.kt`, `EK:SettingsAppearance.kt`,
      `EK:MainActivity.kt` layout. Target: `uix/settings/Components.kt` and pages in
      `uix/settings/pages/`. Expressive components, FUTO's navigation and settings.
- [x] **5.2 First-run setup.** Done as a one-time "Make it yours" step (`uix/settings/LookOnboarding.kt`,
      hooked into `SetupOrMain`): pick a design and shape amount. Existing installs see it once too.
      Source: `EK:Onboarding.kt`, `EK:NewFeatures.kt`. Target: FUTO's
      setup flow on the settings home (`uix/settings/pages/Home.kt` and the setup screens). Pick a
      design, shape amount and features to keep.
- [x] **5.3 Search and backup.** Done: `ThemeCustomizeMenu` makes the new pages searchable; the exporter
      writes the whole DataStore so new settings are included. The photo and custom font files are
      exported too (`appearance/` in the zip); new features that store files must be added to
      `SettingsExporter`. GIF API keys are left out (the user's choice). FUTO has settings search (`pages/Search.kt`) and export
      (`uix/SettingsExporter.kt`); make sure every new setting is included in both.
- [x] **5.4 Credits.** Done (Expressive Keyboard MIT and Pixelify Sans OFL in `ThirdPartyList.kt`). Add Expressive Keyboard (MIT) to `pages/Credits.kt`.

---

# Proposed work (phases 6-9): edit before implementing

To drop an item, delete its whole bullet or change `[ ]` to `[-]`. Items stand alone unless they say
otherwise, and the numbers don't need to stay consecutive. Sizes (S, M, L) are rough estimates.

Proposed for every item: a setting that is **off by default**, so typing behaves as it does now until
it is turned on. Change this line if you want some of them on by default.

`EK:` line numbers are from Expressive 11.3.0 (`41badd2`). FUTO targets were found by searching the
code and still need a closer read when each item is started.

## Phase 6: typing conveniences

- [x] **6.1 Incognito toggle** (S). An action button that stops word learning and clipboard history.
      Source: `EK:KeyboardHeader.kt` (the `incognito` tool, line 743). Target: new action in
      `uix/actions/Registry.kt`; feed it into `InputAttributes.mNoLearning`, which the dictionaries,
      language model and Japanese engine already respect; skip saving in the clipboard listener
      (`ClipboardHistoryAction.kt`) and in `EmojiTracker.kt`.
      Done: `uix/actions/IncognitoAction.kt` (action in the More menu, badge in the action bar that
      turns it off), `InputAttributes.isLearningDisabled()`, clipboard, screenshots, recent emojis and
      RIME's user dictionary. Mozc and RIME pick the change up at the next text field.
- [x] **6.2 Inline calculator** (S). Typing `199+123=` offers the answer; tap to insert it. Off in
      password fields. Source: `Calc` in `EK:Plugins.kt` (line 790), `editorCalculation` in
      `EK:KeyboardService.kt` (line 1257). Target: new evaluator file, shown in the suggestion strip
      (`uix/ActionBar.kt`).
      Done: `uix/InlineCalculator.kt`, offer driven by `LatinIME.onUpdateSelection`; setting on the
      Typing page.
- [-] **6.3 Auto-closing brackets and quotes** (S). Typing `(` adds `)` and leaves the cursor inside.
      Source: `tryAutoPair` in `EK:KeyboardService.kt` (line 1676). Target:
      `latin/inputlogic/InputLogic.java`.
- [x] **6.4 Two hyphens become a long dash** (S). `--` turns into `—`. Source: `mergeDash` in
      `EK:KeyboardService.kt` (line 1581). Target: `InputLogic.java`.
      Done: `InputLogic.tryMergeDashes`, setting `DashMergeSetting` on the Typing page.
- [-] **6.5 Automatic space after punctuation.** Not needed: FUTO already does this, on by default
      (Typing -> Automatic spaces mode -> "Immediate space after suggestions & punctuation").
- [-] **6.6 Move a space past punctuation.** Not needed: the same FUTO mode swaps a space with the
      punctuation typed after it (`tryStripSpaceAndReturnWhetherShouldSwapInstead`; not for `:` `;`).
- [-] **6.7 Space after pasting** (S). Adds a space after text pasted from the keyboard's clipboard.
      Source: `EK:KeyboardService.kt` (line 2932). Target: `uix/QuickClip.kt`,
      `ClipboardHistoryAction.kt`.

## Phase 7: key gestures

Built on 2026-12-05. Settings are on Keyboard settings -> Long-Press Keys & Spacebar, code in `latin/KeyGestures.kt`,
`PointerTracker.onSpaceMove` / `onLongPressed` and `uix/settings/pages/KeyGestureSettings.kt`.
7.1: Enter's popup only gives way in fields with a Send action, and the hold is twice as long.
7.3: lines are 32 dp apart, characters 16 dp (at speed 1.0). Android's "up" on the top line jumps
to the start of the text ("down" on the bottom line to the end). `latin/LineCursor.kt` asks the app
for its line layout (Android 14+) and sends no key from an outermost line; where the app can't say,
it checks such moves with Home / End and puts the cursor back (this one can flicker).

- [x] **7.1 Hold Enter to send** (S). Source: `EK:KeyView.kt` (line 431), `EK:KeyboardService.kt`
      (line 2034). Target: `keyboard/PointerTracker.java`. **Conflict to decide:** FUTO's Enter key
      already has a long-press popup (Shift+Enter, field navigation, shortcuts; see
      `v2keyboard/TemplateKeys.kt`). With this setting on, the popup would have to give way.
- [-] **7.2 Swipe up on a key for its hint symbol** (M). Source: `EK:KeyView.kt`
      (`isIntentionalUpFlick`, line 202; use at line 664), including a sensitivity slider. Target:
      `PointerTracker.java`, which already handles flick keys. Must be tested against swipe typing.
- [x] **7.3 Space bar up/down swipe** (M). Moves the cursor between lines, or switches language.
      Source: `EK:KeyView.kt` (lines 536-610). Target: `PointerTracker.java`, options next to the
      existing space bar settings in `pages/Typing.kt`.
      **Required by the user: no axis lock.** While the space bar stays held, the cursor must switch
      between horizontal and vertical movement at any time, without lifting the finger. Don't copy
      Expressive here: its `vertical` / `horizontal` flags fix the direction of the first movement
      until release.
      - Works for both ways of moving the cursor (swipe, and long press then drag).
      - Track X and Y from separate anchor points. A step on one axis resets the other's anchor, so
        small wobble doesn't add up into an unwanted line jump. Make the vertical step longer than the
        horizontal one (Expressive: 32 dp and 18 dp) and tune on the phone.
      - FUTO only passes horizontal steps (`onMovePointer`), so a vertical path is needed through
        `KeyboardActionListener` and the IMEs. Shift should still select text.
      - Test that moving up from the first line or down from the last doesn't move focus out of the
        text field.
      - If up/down is set to switch language instead, this doesn't apply.
- [x] **7.4 Cursor speed sliders** (S). Horizontal speed for the space bar cursor, plus vertical
      speed if 7.3 is kept. Source: `EK:KeyView.kt` (lines 593-603). Target: same as 7.3.
- [x] **7.5 More space bar long-press actions** (S). Emoji, clipboard, voice input, settings and so
      on, besides FUTO's current choices. Source: `spaceLongAction` in `EK:KeyboardService.kt`
      (line 2958). Target: `PointerTracker.java`, `SettingsValues.java`, `pages/Typing.kt`.
- [x] **7.6 Choose the language key's long press** (S). Source: `globeLongPress` in
      `EK:KeyboardService.kt` (line 3159). Target: `PointerTracker.java`,
      `keyboard/MainKeyboardView.java`.
      7.7 built and checked by the user on 2026-12-05: `PointerTracker.onSwipeCursorMove` (starts
      after 24 dp), `KeyGestures.setSwipeMode`, `uix/actions/SwipeModeAction.kt`; the setting is on the
      Swipe settings page in place of the swipe typing switch.
- [x] **7.7 Full-keyboard cursor** (M). Our own feature, not a port (a quick search of Expressive
      found nothing like it). An alternative to swipe typing: tapping still types, and dragging across
      the letter keys moves the cursor in any direction, like a laptop touchpad.
      - Setting "Swiping across the keys": **Type words** (default), **Move cursor**, **Nothing**.
        It replaces swipe typing rather than running alongside it, so tie it to the existing swipe
        typing switch (`Settings.PREF_GESTURE_INPUT`) instead of adding a second, conflicting one.
      - **Toolbar button** that flips between typing words and moving the cursor, and shows which one
        is active.
      - Reuse the space bar cursor: no axis lock, the speed sliders (7.4), the stop at the top and
        bottom lines (`latin/LineCursor.kt`), selecting with Shift.
      - Start only from letter keys. Leave alone: backspace swipe, space bar, long-press popups,
        sliding from the symbols key to a symbol, flick layouts.
      - Needs a minimum drag distance (probably longer than the space bar's) so that fast, sloppy
        taps still type their letter. Tune on the phone.
      - Target: `keyboard/PointerTracker.java`, `latin/KeyGestures.kt`, `uix/settings/pages/Swipe.kt`,
        new action at the end of `uix/actions/Registry.kt`.

## Phase 8: look and layout

Built on 2026-12-05 and checked by the user on the phone. Enter width, number row
height, panel animation and power saving are on the Keyboard settings page; popup style is on
Long-Press Keys & Spacebar; emoji size and return to letters are in the Emoji action's settings.
Code in `latin/LookSettings.kt`. 8.10 has no blur to turn off; it stops key and popup press
animations, panel animations and the swipe trail.

8.7 was redone after the user's first try (a whole-panel zoom was barely visible): now Expressive's
styles, for letters / symbols / numbers too. Keys are animated in `keyboard/KeyboardTransition.kt`,
panels in `UixManager.panelAnimationModifier`. Only what comes in is animated.

- [x] **8.1 Emoji size slider** (S). Source: `emojiSizeDp` in `EK:Panels.kt` (line 405). Target:
      `uix/actions/EmojiAction.kt`, `uix/actions/emoji/EmojiView.kt`.
- [x] **8.2 Return to letters after an emoji** (S). Source: `EK:KeyboardService.kt` (line 2635).
      Target: `uix/actions/EmojiAction.kt`.
- [x] **8.3 Enter key width** (S). Source: `enterWidth` in `EK:KeyboardUi.kt` (line 879). Target:
      `v2keyboard` layout engine, the same way as `applySpaceBarWidth`.
- [x] **8.4 Number row height** (S). Source: `numberRowScale` in `EK:KeyboardUi.kt` (line 846).
      Target: `v2keyboard` layout engine and keyboard sizing.
- [-] **8.5 Separate colors** (M). Pick background, key, key text, function key and accent colors on
      top of a theme. Source: `EK:KeyPalette.kt` (lines 167-197), color rows in
      `EK:SettingsAppearance.kt`. Target: `uix/theme/ThemeColor.kt`, applied in
      `LatinIME.updateDrawableProvider`.
- [x] **8.6 Long-press popup styles** (M). Shapes, circles, boxes or one panel. Source: `PopupLayer`
      in `EK:KeyView.kt` (line 1071). Target: `keyboard/MoreKeysKeyboardView.java`,
      `MoreKeysKeyboard.java`, theme drawables.
- [x] **8.7 Panel open and close animations** (M). Source: `EK:Animations.kt` (line 340),
      `EK:KeyboardUi.kt` (line 559). Target: `uix/UixManager.kt`.
- [-] **8.8 See-through keyboard** (M). Slider for background transparency. Source: `bgTransparency`
      in `EK:SettingsAppearance.kt`, `EK:KeyboardSurfaces.kt`. Target: `UixManager`
      keyboard background and the IME window.
- [-] **8.9 Blur the app behind the keyboard** (M, needs 8.8). Android 12+ only. It costs battery and
      heats the phone, so Expressive keeps it off. Source: `WindowBlur` in `EK:KeyboardSurfaces.kt`
      (line 217). Target: as 8.8.
- [x] **8.10 Power saving mode** (M). Turns off animations, blur and the swipe trail along with
      Android's battery saver. Source: `PowerState` in `EK:Common.kt` (line 176), `forPower` in
      `EK:KeyboardSettings.kt`, `PowerPage` in `EK:NewFeatures.kt`. Target: new file, read where
      those effects are applied.

## Phase 9: leftovers from phases 1-4

9.2 and 9.9 built on 2026-12-05 and checked by the user on the phone. 9.2 is the
"My font file" emoji style in the Emoji action's settings (picker only). 9.9 is an optional `[skin]`
section in `theme.txt` (or `skin` in `config.json`), read by `theme/serialization/Skin.kt`; example in
`docs/skinned-theme-example/`.

- [-] **9.1 Custom key sound** (S). Import a short audio file. Source: `EK:HapticsEngine.kt`
      (line 194). Target: `KeySounds` in `latin/FeedbackStyles.kt`; add the file to
      `SettingsExporter`.
- [x] **9.2 Custom emoji font** (S). Source: `EK:FontRepository.kt` (line 195). Target:
      `uix/actions/emoji/`; add the file to `SettingsExporter`.
- [-] **9.3 Vibrate on release** (S). Source: `EK:HapticsEngine.kt` (line 318). Target:
      `latin/AudioAndHapticFeedbackManager.java`.
- [-] **9.4 Vibration strength sliders** (S). Source: `EK:HapticsEngine.kt` (lines 284-298). Target:
      `FeedbackStyles.kt` and the Typing page.
- [-] **9.5 Custom press animations** (M). Build or import your own. Source: `EK:Animations.kt`
      (line 111). Target: `uix/theme/KeyAnimations.kt`.
- [-] **9.6 Theme previews with real key skins** (M). Target: `ThemePicker.kt`,
      `uix/KeyboardLayoutPreview.kt`.
- [-] **9.7 Per-design options** (M). Samsung blue Enter, Nothing red Enter, glass tint, pixel
      textures. Source: the skins in `EK:app/src/main/assets/plugins`. Target:
      `presets/ExpressiveDesigns.kt`.
- [-] **9.8 Dot-matrix labels and text shadow** (M). Source: `EK:Skins.kt`. Target: key label
      drawing in `keyboard/KeyboardView.java`.
- [x] **9.9 Skins in custom theme files** (M). Target: `uix/theme/ZipThemes.kt`,
      `uix/theme/serialization/`.

---

## Progress log
- 2026-12-11: cursor magnifier, idea from ios-keyboard-android (github.com/qxmcu/ios-keyboard-android,
  Apache 2.0), tried by the user: while the cursor is moved with the space bar, an enlarged capsule floats just
  above the app's caret (position from `CursorAnchorInfo`, requested only during the gesture;
  `LatinIME.onUpdateCursorAnchorInfo` → `UixManager.setCursorCaret`, drawn in `uix/CursorLoupe.kt`). Falls back to
  the suggestion bar when the app doesn't report its caret or it's behind the keyboard; never in password fields.
- 2026-12-11: drag selected text with the space bar, from ios-keyboard-android, tried by the user
  (`DragSelectedTextSetting`, off). While sliding only a caret moves (position tracked in GeneralIME, snapped to
  word/space/punctuation edges by `DropPoints`; the magnifier shows the dragged text highlighted there); the
  text moves once on release and spaces are tidied (`MoveTidy`, ported with its licence header; also spaces a
  word landing after . , ! ? ; :). Spaces at the ends of the selection stay put; opening or closing a field
  cancels the drag. Tests: `MoveTidyTest`, `DropPointsTest`.
  Lessons for engine code that edits text itself (took four rounds on the phone):
  - Don't edit on every gesture step: the app's late selection reports make InputLogic reset its expected
    selection mid-gesture. Track positions yourself and edit once.
  - Call `InputLogic.finishComposing()` first, or a word picked up for suggestions gets replaced.
  - `commitText("")` over a selection deletes nothing through `InputConnectionInternalComposingWrapper` (it
    types committed characters); delete with `deleteTextBeforeCursor`.
  - `InputConnectionWithBufferingWrapper` queues and merges commits/deletes until `send()`, but `setSelection`
    goes straight through: call `conn.send()` after each edit (`GeneralIME.replaceText`).
- 2026-12-11: two more ideas from ios-keyboard-android, tried by the user: swipe sideways on the suggestion bar
  to undo/redo (`SwipeUndoRedoSetting`, off; only over suggestions or an empty bar); hold "." in URL and email
  fields for .com/.org/.net/.edu/.io/.co (`PeriodKey` in `TemplateKeys.kt`).
- 2026-12-05: settings cleanup (the three entries below were tried by the user): section labels on the Keyboard & Typing and
  Text prediction pages (`userSettingSection`), all backspace options together, transitions and power saving
  moved to Theme -> Animations, duplicate corner slider removed from Theme -> Shapes, search and keyboard
  theme panel fixes.
- 2026-12-05: key press animation picker removed at the user's request (a finger covers the key). Keys
  still shrink the way the theme asks.
- 2026-12-05: FUTO's legacy swipe decoder removed at the user's request: the settings switch, the native
  `suggest/policyimpl/gesture` code and the silent fallback to it. FUTO Swipe (neural) is the only swipe
  decoder; the dictionaries only handle typing.
- 2026-12-05: 7.7 done (full-keyboard cursor with a toolbar button), checked by the user on the phone.
  Phases 6-9 are complete.
- 2026-12-05: phase 9 done (9.2, 9.9), checked by the user on the phone.
- 2026-12-05: phase 8 done (8.1-8.4, 8.6, 8.7, 8.10), checked by the user on the phone. 8.7 grew into
  Expressive's transitions between letters, symbols and panels.
- 2026-12-05: phase 7 done (7.1, 7.3-7.6). The user checked the two-way cursor and its stop at the top
  and bottom lines on the phone; hold Enter to send and the long-press actions weren't reported on.
- 2026-12-05 `886478f17`: titled option lists (emoji style, number row style, haptic feel, key sound,
  swipe suggestions, compact paste) get their own group, so their top corners are rounded
  (`UserSetting.ownSection`; set it on any new setting that draws a `SettingRadio`).

Newest first. One line per landed step: date, commit, what changed.

- 2026-12-05: phase 6 done and checked by the user on the phone: incognito (6.1), inline calculator (6.2),
  two hyphens to a long dash (6.4). 6.5 and 6.6 turned out to exist in FUTO already.
- 2026-12-05: the Translate action has its own icon (`drawable/translate.xml`); it shared the globe with the
  language switch.
- 2026-12-05: vibration and sound settings apply while the keyboard is open (`AudioAndHapticFeedbackManager` is
  refreshed from the settings-changed listener in `LatinIME`).
- 2026-12-05: swipe down on the suggestion bar hides the keyboard (`SwipeDownToHideSetting` in `uix/ActionBar.kt`,
  default on, toggle on the Keyboard settings page; from EK:KeyboardHeader.kt). Not on the CJK expandable candidate
  bar, where swiping down already expands the candidates.
- 2026-12-05: the build fails if the swipe models are missing or Git LFS placeholders (`checkSwipeModels` in
  `build.gradle`); such a build crashed on the first swipe.
- 2026-12-05: release prep: "powered by FUTO Swipe" notice (Swipe page and Credits; the model license requires it,
  keep it); update checks open this fork's GitHub releases (`RELEASES_URL` in `updates/Update.kt`); FUTO's updates
  notice removed. Still needed before a release: own signing key (`keystore.properties`).
- 2026-12-05: renamed to "Ultimate Keyboard", package `com.markvoronin.ultimatekeyboard` (installs as a new
  app; the old `org.futo.inputmethod.latin.unstable` install is separate).
- 2026-12-05: "Theme color" at the top of the Themes page (swatches, any color by hue/saturation/hex, automatic):
  `uix/theme/ThemeColor.kt` (`ThemeSeedColorSetting`, seed scheme from EK:Theme.kt), used by the Expressive and
  Material 3 designs and the Dynamic themes. Not ported: EK's per-element color overrides (accent, key background,
  key text, function keys). The Compose preview renderer fails on this project's material3 (NoSuchMethodError).
- 2026-12-05: fixed a crash opening the GIF (and Emoji) settings from the Actions page: the page linked to
  `actions/<id>` instead of the menu's `navPath`.
- 2026-12-05: "Key corner roundness" slider also on Keyboard settings, next to the spacing sliders (it was hard to find
  under Themes -> Customize -> Shapes).
- 2026-12-05: sub-pages keep their title bar fixed while scrolling (`PageSurface` + `LocalPageHeader`;
  `ScreenTitle(showBack = true)` hands its title to the page; wrap new nav destinations in `PageSurface`).
  Removed the Theme page's own keyboard preview button (the pinned typing field replaces it).
- 2026-12-05: live settings preview: a typing field pinned to the bottom of every settings page (`TryTypingField` in
  `SettingsNavigator`, activity `adjustResize`) keeps the keyboard open under a scrolling page; layout prefs
  (space bar width, row spacing, key gap, custom symbols) rebuild the keyboard at once (`LatinIME.liveLayoutListener`).
- 2026-12-05: phase 4 done: haptic feels, synthesized key sounds, space bar width, key gap, custom long-press symbols.
- 2026-12-05: 3.1 emoji styles done: phase 3 complete (3.5 and 3.6 dropped).
- 2026-12-05: 3.3 GIF action and 3.2 clipboard look done.
- 2026-12-05: 3.4 translator action done.
- 2026-12-05: 3.5 and 3.6 dropped by the user; the AI Fix implementation was removed again. INTERNET kept for 3.3/3.4.
- 2026-12-05: app renamed "FUTO Expressive" (English `strings-appname.xml`, dev flavor, setup/credits text; translated
  locales still use the old name); icons for Misc/Credits on Home; settings pages slide, and predictive back
  slides instead of the library's default zoom-out (`predictivePop*Transition` in `SettingsNavigator`).
- 2026-12-05: phase 5 done (5.1-5.4): Expressive settings app look, theme subpages, first-run look step, credits.
- 2026-12-05: phase 2 done (2.1–2.3): expressive header chips/pill toolbar/menu morph + photo transparency; QuickClip collapsed paste button, password masking & live clipboard sync; TextEditAction Home/End/Select All/Cut & select-mode auto-clear.
- 2026-12-05: 1.5 + 1.6 done (phase 1 complete): key fonts + letter weight; photo behind keys + key opacity.
- 2026-12-05: 1.3 + 1.4 done: shape amount + accent shapes; press/popup animations and speed.
- 2026-12-05: 1.1 + 1.2 done: key skins (materials, fills, borders, shadows, glow) and 9 design presets.
  Also: `build.gradle` git version lookups switched to `providers.exec` (Gradle 9 removed `Project.exec`).
- 2026-12-05: phase 0 done: `:expressive` module removed, minSdk back to 24.
- 2026-12-05: plan written (this file).
- 2026-12-03 `dd4a293cb`: experiment: imported all of Expressive as an `:expressive` module (to be
  removed in phase 0).
- 2026-12-03 `5e7dcaa43`: Material 3 Expressive theme, Expressive key shapes, palette and spring
  press animation behind the "Expressive keys" setting; `NOTICE-EXPRESSIVE.md`.
