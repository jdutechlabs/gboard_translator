# Ritmada Keyboard

Ritmada Keyboard is a custom Android soft keyboard (IME) written in Kotlin for fast,
offline-first everyday typing. It has a Gboard-inspired QWERTY layout, multilingual
suggestions and autocorrect, glide typing, clipboard history, voice input, translation,
emoji search, GIF search, themes, and keyboard layout controls.

## Features

### Typing and layout
- QWERTY layout with shift, backspace, space, enter, symbols page (`?123`), and emoji page.
- Multi-touch pointer tracking with commit-on-key-down, key press popup preview, and
  nearest-key gap hit testing for fast two-thumb typing.
- Long-press letter accents/symbols popup row.
- Long-press delete repeats quickly and deletes a whole word after 8 repeats; swipe left
  on delete removes the previous word; swipe space left/right moves the cursor by word.
- Optional number row, light/dark plus three custom color presets (`ocean`, `sunset`,
  `forest`), adjustable keyboard height (200–360 dp), and one-handed left/right offset.
- Optional glide typing (off by default; enable it in settings): slide across letters
  and GlideDecoder matches the path to dictionary word shapes. Small taps and short
  drifts stay normal key presses; a deliberate glide needs several samples, a wider
  travel span, and multiple letter keys.
- Floating keyboard mode is not implemented; the docked keyboard with adjustable height
  and one-handed offset covers compact use without overlay permission.

### Smart typing
- Bundled starter dictionaries for English, Pidgin, Yoruba, Hausa, and Igbo.
- Top-bar suggestions with tap-to-commit and long-press-to-remove-from-personal-dictionary.
- Autocorrect on space/punctuation with a 3-second Undo button, next-word prediction
  from bigrams and frequency, auto-capitalization, and double-space period. One- and
  two-letter words are left alone, short words allow only one edit, corrected words
  keep title/all-caps case, and Enter respects `IME_FLAG_NO_ENTER_ACTION`.
- Each new input session starts on the letter page with shift cleared.
- Personal dictionary add/remove and text shortcut expansion (for example `brb` ->
  `be right back`) configured in settings.
- Active language can be switched from the keyboard top bar or settings; the IME subtype
  updates with the selected language.

### Clipboard, voice, translate, emoji, GIF
- Clipboard history captured while the keyboard is active, with pin/unpin and delete
  controls in the top-bar clipboard panel (history capped at 30 entries).
- Voice input using Android `SpeechRecognizer`; grant microphone permission from settings
  and tap the mic shortcut on the keyboard.
- Translation with Groq chat completions (`openai/gpt-oss-120b`) and source-aware prompts.
  Choose **Hinglish** to translate English into natural Hindi-English written in Latin
  letters, or choose **English** to translate Hinglish into English. Tap the globe shortcut
  to translate selected text (or text before the cursor); long-press it to cycle the target
  language. The target can also be chosen in settings.
- Emoji search panel with keyword filtering, plus GIF search using Tenor v2. Selecting a
  GIF commits it as image content when supported by the editor, otherwise inserts its URL.

## Privacy and security

- Basic typing, suggestions, autocorrect, dictionaries, and glide typing work fully offline.
- Network access is used only for explicit voice, translation, and GIF requests.
- Password fields are detected from `EditorInfo` password variations and
  `IME_FLAG_NO_PERSONALIZED_LEARNING`. In password fields the keyboard never learns,
  never shows suggestions or autocorrects, never reads or writes the clipboard, never
  glides, never translates, never starts voice input, and never uses the network; it only
  commits typed characters.
- Clipboard history is not captured while a password field is active.
- No API keys are hardcoded. `GROQ_KEY` and optional `GIF_KEY` are supplied as GitHub
  repository secrets and Gradle properties (`-PGROQ_KEY`, `-PGIF_KEY`) into `BuildConfig`.

## Build APK with GitHub Actions

1. Push changes to the repository.
2. Push triggers the `build-apk` Actions workflow. Open the **Actions** tab and wait for
   the latest run to finish.
3. Open the latest run, download the `ritmada-keyboard-debug` artifact (the downloaded
   file is `ritmada-keyboard-debug.zip`), unzip it, install `app-debug.apk` on the phone.
   Allow install from unknown sources if prompted.

The workflow runs `gradle :app:testDebugUnitTest :app:assembleDebug` with JDK 17 and
uploads the APK as the artifact named `ritmada-keyboard-debug`.

## Enable the keyboard

1. Install `app-debug.apk`.
2. Go to **Settings -> System -> Languages & input -> On-screen keyboard -> Manage
   keyboards**.
3. Turn **Ritmada Keyboard** ON.
4. Switch to Ritmada Keyboard with the keyboard picker.

Open the **Ritmada Keyboard** app (or the top-bar settings icon) to configure theme,
height, number row, sound, vibration, glide typing, one-handed mode, languages, personal
dictionary, text shortcuts, translate target, and microphone permission.

## Secrets

- `GROQ_KEY` is required for translation; if missing, the keyboard shows a friendly
  "GROQ_KEY is not configured" message.
- `GIF_KEY` is optional for GIF search; if missing, the GIF tab shows
  "GIF key not configured".
- Configure both as GitHub repository secrets. The workflow passes them to Gradle as
  `-PGROQ_KEY` and `-PGIF_KEY`; no API keys are committed to source.

## Tests

JVM unit tests cover the suggestion engine, glide decoder, clipboard history filtering,
password guard predicate, and Robolectric keyboard input integration (typing, delete,
space, enter, shift, symbols, page reset, auto-cap fallback, and glide defaults):

- `SuggestionEngineTest.kt`
- `GlideDecoderTest.kt`
- `ClipboardHelperTest.kt`
- `PrivacyGuardTest.kt`
- `KeyboardInputTest.kt`
