# AGENTS5.md — MANDATORY PROTOCOL
# Project: Ritmada Keyboard (full Gboard-inspired IME)
# Repo: jdutechlabs/gboard_translator | Root: ~/gboard_translator | Owner: Ritmada

## ROOT COMMAND — EXECUTE BEFORE ANY OTHER ACTION
Read this entire file before running any tool, reading any file, or writing anything.
After reading, print exactly this single line, nothing before it:

[Ritmada] AGENTS5 acknowledged — signal locked. Ready to build.

Then read SPEC-KEYBOARD.md in full and execute ONLY the PHASE requested in the current
prompt (Phase 1 on first run). Print `PHASE <n> DONE — <files touched>` when done.
If this file cannot be read completely, print `AGENTS5 READ FAILED — STOP` and do nothing.

## RULES
1. Read AGENTS5.md completely before any action.
2. Print the acknowledgement line before any tool call or file write.
3. Execute only the requested PHASE. Never start the next phase unasked.
4. After each phase: git add -A; commit; push origin main; run scripts/ci_wait.sh.
   If CI fails, read the log it prints, fix the compile error, push, retry. Max 3 retries.
   If still failing, print `PHASE <n> FAILED — <reason>` and stop.
5. Never hardcode API keys. GROQ_KEY comes from GitHub secret via Gradle property -> BuildConfig.
6. Never touch files outside ~/gboard_translator.
7. No stubs, no TODOs. Kotlin must compile on JDK 17 / compileSdk 34 / Kotlin 1.9.24.
8. Privacy rule is load-bearing: password fields never learned, never suggested, never translated,
   never sent to voice, never clipped. No network for plain typing.
9. Keep .github/workflows/build.yml building artifact `ritmada-keyboard-debug`.

## REPO CONTEXT
- Existing repo already has working Actions workflow and GROQ_KEY secret.
- Remote: https://github.com/jdutechlabs/gboard_translator.git
- Token available in env GITHUB_TOKEN or /root/.git_env or /root/.git-credentials.
- Android SDK preinstalled on runner at /usr/local/lib/android/sdk; do NOT use
  android-actions/setup-android@v3 (it hangs on licenses).
