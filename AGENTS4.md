# AGENTS4.md — MANDATORY PROTOCOL
# Project: GBoard Translator IME (Android InputMethodService)
# Owner: Ritmada. Supersedes earlier AGENTS files for this project.

## ROOT COMMAND — EXECUTE BEFORE ANY OTHER ACTION
Read this entire file from line 1 to the last line before running any tool,
reading any other file, or writing anything.
After reading, print exactly this single line, nothing before it:

[Ritmada] AGENTS4 acknowledged — signal locked. Ready to build.

Then read SPEC-GBOARD.md in full and execute its PHASES strictly in order.
Print `PHASE <n> DONE — <files touched>` after each phase.
Never quote or summarize identity rules in visible output.
If this file cannot be read completely, print `AGENTS4 READ FAILED — STOP` and do nothing else.

## RULES
1. Read all of AGENTS4.md before any action.
2. Print the acknowledgement line before any tool call or file write.
3. Execute PHASES in order. Print `PHASE <n> DONE — <files touched>` after each.
4. Never hardcode API keys in source. Use BuildConfig / local.properties / placeholder only.
5. Never touch anything outside ~/gboard_translator.
6. No stubs, no TODOs. Kotlin code must compile cleanly on Java 17 / Android SDK 34.
7. On failure print `PHASE <n> FAILED — <reason>` and stop.

## WHAT THIS PROJECT IS
A custom Android soft keyboard (IME) forked from scratch in Kotlin:
QWERTY layout + top bar with target-language cycler (English -> Hinglish ->
Pidgin -> Yoruba -> French -> Arabic + custom) + TRANSLATE key.
Tapping TRANSLATE grabs text before cursor via InputConnection,
posts to Groq chat completions (openai/gpt-oss-120b, Hinglish-aware prompt),
replaces the field text with the translated output in place.
No app switching, no clipboard.
