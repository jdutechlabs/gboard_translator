# SPEC-KEYBOARD.md — Ritmada Keyboard

## Identity
- App label: Ritmada Keyboard
- Package / namespace / applicationId: com.ritmada.keyboard
- Language: Kotlin | minSdk 26 | compileSdk 34 | targetSdk 34
- Gradle 8.7 / AGP 8.5.2 / Kotlin 1.9.24 / JDK 17
- Dependencies: okhttp 4.12.0, junit 4.13.2 (testImplementation)
- Build: GitHub Actions only (no local Android SDK)
- Existing GROQ_KEY secret and Gradle property -PGROQ_KEY must keep working.

## Architecture (files to create under app/src/main/java/com/ritmada/keyboard/)
- KeyboardService.kt : InputMethodService. Lifecycle, input connection, password detection,
  loads Prefs, hosts KeyboardContainer, routes key events to InputConnection.
- KeyboardView.kt : custom View drawn on Canvas for low-end speed.
  - draws rounded keys, backgrounds, labels, popup preview, glide trail
  - multi-touch pointer tracking (ACTION_DOWN/POINTER_DOWN/MOVE/UP/CANCEL)
  - hit test: inside key rect, else nearest key center within 1.2*keyHeight (fills gaps)
  - commit on DOWN for fast two-thumb typing (no dropped letters)
  - popup preview above key on DOWN; optional sound (SoundEffectConstants.CLICK) and
    haptic (HapticFeedbackConstants.KEYBOARD_TAP)
  - long press (>=350ms) on letter -> accent/symbol popup row (tap to commit)
  - long press on delete: repeat deletes char every 60ms; after 8 repeats delete whole word
  - swipe left on delete: delete previous word
  - swipe left/right on space: move cursor by word (sendKeyEvent DPAD_LEFT/RIGHT or
    setSelection via InputConnection)
  - glide mode: accumulate pointer path on MOVE; on UP pass path to GlideDecoder
- KeyboardLayout.kt : key definitions. QWERTY rows, optional number row, symbols page,
  emoji page. Each Key: label, code/action, width weight, longPress labels.
- KeyboardContainer.kt : LinearLayout vertical. Top bar (3 suggestion TextViews + shortcuts:
  clipboard, mic, settings/theme). Below: KeyboardView.
- SuggestionEngine.kt : pure Kotlin (NO Android imports, unit-testable).
  - word frequency map, bigram next-word map, personal dictionary map per language
  - autocorrect: edit distance <=2, choose highest frequency candidate; return undo token
  - next-word prediction from bigram + top frequency fallback
  - auto-capitalize after . ! ? and start of field
  - double space -> ". "
  - language param: en, pcm (Pidgin), yo (Yoruba), ha (Hausa), ig (Igbo)
  - learnWord(word, lang) updates personal dict (only when not password field)
- GlideDecoder.kt : pure Kotlin. Resample path to 16 points, normalize by bounding box +
  start/end, compare to word shapes computed from key centers; return best word under threshold.
  Limit words length 3..10; cache shapes.
- ClipboardHelper.kt : listens ClipboardManager primary clip while keyboard active; keeps
  local history list (max 30) with pin/delete; skips when password field.
- VoiceInput.kt : SpeechRecognizer wrapper. RECORD_AUDIO permission requested in SettingsActivity.
  onResults -> commit text.
- TranslateHelper.kt : port existing Groq translator (chat completions, openai/gpt-oss-120b,
  Hinglish-aware prompt) using BuildConfig.GROQ_KEY. Target language from Prefs or cycle.
- Prefs.kt : SharedPreferences wrapper: theme (light/dark/custom colors), keyboard height dp,
  number row on/off, sound, vibration, one-handed side (off/left/right), languages enabled,
  translate target, personal dictionary, shortcuts map.
- SettingsActivity.kt : launcher activity (MAIN/LAUNCHER) so app appears in drawer.
  Sections: Themes (light/dark/custom color pickers simplified to presets), Height slider,
  Number row toggle, Sound/vibration, One-handed left/right, Languages, Personal dictionary,
  Text shortcuts, Voice permission button, About.
- EmojiData.kt : bundled emoji list + keywords for search.
- GifProvider.kt : Tenor v2 search using BuildConfig.GIF_KEY (optional; if empty show
  "GIF key not configured"). Commit GIF via commitContent if supported, else paste URL.
- Assets: assets/dict/en.txt, pcm.txt, yo.txt, ha.txt, ig.txt — starter word lists
  (at least 300 common words each; user learning extends).

## Manifest / XML
- AndroidManifest.xml:
  <uses-permission INTERNET/> <uses-permission RECORD_AUDIO/>
  service .KeyboardService with permission BIND_INPUT_METHOD, exported true,
  intent-filter android.view.InputMethod, meta-data android.view.im -> @xml/method
  activity .SettingsActivity exported true with MAIN/LAUNCHER
  application label "Ritmada Keyboard"
- res/xml/method.xml: input-method with subtypes for English, Pidgin, Yoruba, Hausa, Igbo
  (imeSubtypeMode keyboard, locales en_US, en_NG, yo_NG, ha_NG, ig_NG).
- res/values/strings.xml: app_name Ritmada Keyboard.

## Touch rules (critical)
- Every pointer commits independently; two thumbs never drop a letter.
- Key hit region includes gap (nearest key).
- Popup preview + highlight on down; optional sound/vibrate.
- Long press accents/symbols; long press delete repeats then word delete; swipe delete left word.
- Space swipe moves cursor; double space period.
- Glide typing: slide across letters -> best word from decoder.

## Privacy
- isPasswordField(EditorInfo): inputType variation PASSWORD / WEB_PASSWORD / VISIBLE_PASSWORD
  or IME_FLAG_NO_PERSONALIZED_LEARNING. Also detect by inputType class text + variation.
- In password field: no learning, no suggestions/autocorrect, no clipboard read/write,
  no translate, no voice, no glide, no network. Plain commitText only.
- Basic typing works fully offline. Only voice/translate/GIF use network when tapped.

## CI / WORKFLOW
Replace .github/workflows/build.yml with:
  name: build-apk
  on: [push, workflow_dispatch]
  jobs:
    build:
      runs-on: ubuntu-latest
      steps:
        - uses: actions/checkout@v4
        - uses: actions/setup-java@v4
          with: { distribution: temurin, java-version: '17' }
        - uses: gradle/actions/setup-gradle@v3
        - name: Accept Android SDK licenses
          run: |
            SDK="/usr/local/lib/android/sdk"
            echo "ANDROID_HOME=$SDK" >> $GITHUB_ENV
            echo "ANDROID_SDK_ROOT=$SDK" >> $GITHUB_ENV
            yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --licenses > /dev/null 2>&1 || true
        - name: Test and Build
          env:
            GROQ_KEY: ${{ secrets.GROQ_KEY }}
          run: gradle :app:testDebugUnitTest :app:assembleDebug -PGROQ_KEY="${GROQ_KEY}" --no-daemon
        - uses: actions/upload-artifact@v4
          with:
            name: ritmada-keyboard-debug
            path: app/build/outputs/apk/debug/app-debug.apk

## app/build.gradle.kts requirements
- namespace/applicationId com.ritmada.keyboard
- buildFeatures { buildConfig = true }
- buildConfigField("String","GROQ_KEY","\"$groqKey\"") from project property GROQ_KEY
- buildConfigField("String","GIF_KEY","\"$gifKey\"") from project property GIF_KEY (default "")
- testImplementation("junit:junit:4.13.2")

## PHASES

### PHASE 1 — Basic typing and touch
- Rename app to Ritmada Keyboard, package com.ritmada.keyboard. Remove old translatorime files
  (keep code available in git history; TranslatorApi comes back in Phase 4).
- KeyboardService + KeyboardContainer + KeyboardView + KeyboardLayout.
- QWERTY + shift + backspace + space + enter + basic numbers via long press? (symbols in P2).
- Multi-touch commit on DOWN, popup preview, sound/vibrate, nearest-key hit test.
- SettingsActivity skeleton (launcher) with placeholder prefs screen.
- Update workflow to run testDebugUnitTest + assembleDebug, artifact name ritmada-keyboard-debug.
- Commit + push + scripts/ci_wait.sh. Must be green before PHASE 1 DONE.

### PHASE 2 — Symbols, emoji, themes, layout modes
- Number row toggle, symbols page (?123), emoji page with basic categories.
- Themes: light, dark, 3 custom preset color sets; applied to KeyboardView + top bar.
- Adjustable height (prefs dp 200..360), one-handed left/right offset.
  Floating mode: if implemented, only a compact centered board (no overlay permission);
  otherwise explicitly omit and note in README.
- Long press accents/symbols popup row.
- Top bar shortcuts: clipboard icon, mic icon (placeholder action), settings/theme icon.
- Commit + push + CI green.

### PHASE 3 — Smart typing
- SuggestionEngine pure Kotlin + assets dictionaries (en, pcm, yo, ha, ig).
- Top bar 3 suggestions live; tap to commit; long press suggestion to remove from personal dict.
- Autocorrect on space/punctuation with undo: show small "Undo" button/last word restore
  for 3 seconds via top bar or toast-like overlay.
- Next-word prediction (bigram + freq), auto-capitalize, double-space period.
- Personal dictionary add/remove in Settings; text shortcuts (e.g. "brb" -> "be right back")
  expanded on space.
- Multilingual: switch language via top bar long press or settings; service updates subtype.
- JVM unit tests in app/src/test/java/com/ritmada/keyboard/SuggestionEngineTest.kt:
  autocorrect, next-word, double space, shortcut, personal dict, language isolation.
- Commit + push + CI green.

### PHASE 4 — Glide, clipboard, voice, translate, GIFs, extras
- GlideDecoder + glide path capture in KeyboardView; enable/disable in prefs.
- ClipboardHelper history with pin/delete UI in top bar popup; password-safe.
- VoiceInput: SpeechRecognizer; SettingsActivity requests RECORD_AUDIO; mic shortcut commits result.
- TranslateHelper: port Groq translator; translate selected/before-cursor text to target
  from Prefs; top bar shortcut; password-safe; no key -> friendly message.
- Emoji search panel (keyword search), GIF search via Tenor using BuildConfig.GIF_KEY;
  commitContent for GIF if supported else paste URL.
- README update: full feature list, build APK instructions, enable keyboard, privacy notes.
- Unit tests for GlideDecoder + clipboard history filtering + password guard predicate.
- Commit + push + CI green. Final report.

## README build instructions (must contain)
- Push triggers Actions build; open Actions -> latest run -> Artifacts -> ritmada-keyboard-debug.zip
  -> unzip -> app-debug.apk -> install.
- Enable: Settings -> System -> Languages & input -> On-screen keyboard -> Manage keyboards ->
  Ritmada Keyboard ON; switch via keyboard picker.
- Secrets: GROQ_KEY required for translate; GIF_KEY optional for GIF search.
- Privacy: no network for basic typing; password fields never learned/clipped/translated.
