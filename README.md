# Ritmada Keyboard

Ritmada Keyboard is a custom Android soft keyboard (IME) written in Kotlin. It is
built for fast everyday typing with a Gboard-inspired layout, multi-touch input,
long-press accents and symbols, symbols and emoji pages, themes, an optional
number row, adjustable height, and one-handed left/right alignment.

## Current features (Phase 2)

- QWERTY layout with shift, backspace, space, enter, and multi-touch support.
- Commit on key down, key press popup preview, nearest-key gap hit testing,
  optional click sound and haptic feedback.
- Long-press letter accents/symbols popup row.
- Long-press delete repeats and deletes a word; swipe left on delete removes
  the previous word; swipe space left/right moves the cursor by word.
- Symbols page (`?123`) and emoji page with categories.
- Number row toggle.
- Light and dark themes plus three custom preset color sets (`ocean`, `sunset`,
  `forest`).
- Adjustable keyboard height (200–360 dp) and one-handed left/right offset.
- Top bar with suggestion slots and clipboard, mic, and settings shortcuts.
- Basic typing works fully offline.

## Floating mode

Floating keyboard mode is not implemented. The keyboard remains docked; the
adjustable height and one-handed left/right offset controls in the app settings
cover compact and one-handed use without requiring overlay permission.

## Build on GitHub Actions

1. Push this repository to GitHub.
2. Open the **Actions** tab and wait for the `build-apk` workflow to finish.
3. Open the latest run, download the `ritmada-keyboard-debug` artifact, unzip
   it, and install `app-debug.apk`.

## Install and enable

1. Install `app-debug.apk` on the phone (allow install from unknown sources if
   prompted).
2. Go to **Settings → System → Languages & input → On-screen keyboard → Manage
   keyboards**.
3. Turn **Ritmada Keyboard** ON, then switch to it with the keyboard picker.

## Settings

Open the Ritmada Keyboard app (or the top bar settings icon) to configure theme,
keyboard height, number row, sound, vibration, and one-handed mode.

## Secrets

- `GROQ_KEY` is required for translation support in a later update.
- `GIF_KEY` is optional for GIF search in a later update.
- Keys are supplied through GitHub repository secrets and Gradle properties;
  no API keys are hardcoded in source.

## Privacy

Basic typing requires no network access. Password fields never trigger
learning, suggestions, clipboard access, translation, or voice capture.
