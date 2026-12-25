# R Translator — GBoard-style Translator IME

A custom Android soft keyboard (InputMethodService) written in Kotlin. It shows a
QWERTY layout with a top bar containing a target-language cycler and a TRANSLATE
key. Tapping TRANSLATE reads the text before the cursor directly through
`InputConnection`, sends it to Groq chat completions (`openai/gpt-oss-120b`,
Hinglish-aware prompt), and replaces the field text in place. No app switching
and no clipboard involved.

## Build on GitHub Actions

1. Push this repository to GitHub.
2. Open the **Actions** tab and wait for the `build-apk` workflow to finish.
3. Download the `translator-ime-debug` artifact — it contains `app-debug.apk`.

## Set the GROQ_KEY secret

In the repository go to **Settings → Secrets and variables → Actions**, create a
new repository secret named `GROQ_KEY`, and paste your Groq API key as the value.
The workflow passes it to Gradle as `-PGROQ_KEY="${GROQ_KEY}"`, which becomes
`BuildConfig.GROQ_KEY`. The key is never hardcoded in source.

## Install on your phone

1. Copy `app-debug.apk` to the phone and install it (allow install from unknown
   sources if prompted).
2. Go to **Settings → System → Languages & input → On-screen keyboard**.
3. Enable **R Translator** and select it as the active keyboard.

## Usage

1. Pick the target language with the **→ &lt;lang&gt;** button (cycles through
   English, Hinglish, Pidgin, Yoruba, French, Arabic).
2. Type your text (for example Hinglish).
3. Tap **TRANSLATE** — the text before the cursor is replaced in place with the
   translation.

## Local fallback note

If `BuildConfig.GROQ_KEY` is empty (no `GROQ_KEY` provided at build time), the
translate button produces no replacement text and a warning is logged without any
key. Rebuild with `-PGROQ_KEY=...` to enable translation, for example:

```
gradle :app:assembleDebug -PGROQ_KEY="your-key-here"
```

## Add languages

Edit the `targets` list in
`app/src/main/java/com/ritmada/translatorime/TranslatorIME.kt` and rebuild.
