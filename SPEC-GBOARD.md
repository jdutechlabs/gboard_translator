# SPEC-GBOARD.md — GBoard Translator IME build spec

## Project tree (create exactly)
~/gboard_translator/
├── AGENTS4.md
├── SPEC-GBOARD.md
├── README.md
├── .gitignore
├── .github/
│   └── workflows/
│       └── build.yml
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradle/wrapper/gradle-wrapper.properties
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── res/
│       │   ├── xml/method.xml
│       │   └── values/strings.xml
│       └── java/com/ritmada/translatorime/
│           ├── TranslatorIME.kt
│           └── TranslatorApi.kt

## Tech constraints
- Kotlin, Android SDK compileSdk 34, minSdk 26, targetSdk 34.
- Gradle 8.7, Android Gradle Plugin 8.5.2, Kotlin 1.9.24.
- Dependencies: okhttp 4.12.0 only (no coroutines required; callback works).
- Package: com.ritmada.translatorime
- No Android Studio. APK builds on GitHub Actions ubuntu-latest with JDK 17.

## AndroidManifest.xml requirements
- <uses-permission android:name="android.permission.INTERNET"/>
- service .TranslatorIME with android:permission="android.permission.BIND_INPUT_METHOD"
  and android:exported="true"
- intent-filter action android.view.InputMethod
- meta-data android:name="android.view.im" android:resource="@xml/method"
- application label "R Translator", default icon @android:drawable/ic_menu_edit

## res/xml/method.xml
<?xml version="1.0" encoding="utf-8"?>
<input-method xmlns:android="http://schemas.android.com/apk/res/android">
    <subtype android:label="R Translator" android:imeSubtypeMode="keyboard"/>
</input-method>

## TranslatorApi.kt contract
object TranslatorApi {
    // Key read from BuildConfig.GROQ_KEY (fallback empty)
    // Endpoint: https://api.groq.com/openai/v1/chat/completions
    // Model: openai/gpt-oss-120b
    // temperature 0.2, max_tokens 512
    // System prompt MUST contain:
    //   "Translate into <target>. Hinglish is Hindi written in Latin script —
    //    translate the meaning naturally. If already in target, translate to English.
    //    Output ONLY the translation, no quotes, no explanation."
    fun translate(text: String, target: String, callback: (String?) -> Unit)
}
- Uses OkHttpClient with 15s connect / 30s read timeout.
- On non-2xx or exception: callback(null).
- Never prints the key to logcat.

## TranslatorIME.kt contract
class TranslatorIME : InputMethodService()
- onCreateInputView(): LinearLayout vertical, dark bg 0xFF1A1A1A
  Top bar (horizontal):
    - Button cycling targets listOf("English","Hinglish","Pidgin","Yoruba","French","Arabic")
      label "→ <target>"; wraps index mod size
    - Button "TRANSLATE" bg 0xFF2E7D32, weight 1.6 -> translateField()
  Rows: "qwertyuiop", "asdfghjkl", "zxcvbnm" — each char a Button weight 1.0
  Bottom row: shift ("⇧"), backspace ("⌫", deleteSurroundingText(1,0)),
              space (weight 3.0, commitText(" ",1)), enter ("⏎", performEditorAction SEND else newline)
- translateField():
    val before = currentInputConnection?.getTextBeforeCursor(4000, 0)?.toString()
    if empty return
    TranslatorApi.translate(before, target) { out ->
        Handler(Looper.getMainLooper()).post {
            if (!out.isNullOrEmpty()) {
                ic.deleteSurroundingText(before.length, 0)
                ic.commitText(out, 1)
            }
        }
    }
- No network on main thread (OkHttp enqueue async).

## Gradle files
- settings.gradle.kts: pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
  dependencyResolutionManagement { repositoriesMode.set(FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
  rootProject.name = "TranslatorIME"; include(":app")
- root build.gradle.kts: plugins { id("com.android.application") version "8.5.2" apply false; id("org.jetbrains.kotlin.android") version "1.9.24" apply false }
- app/build.gradle.kts:
  plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
  android { namespace = "com.ritmada.translatorime"; compileSdk = 34
    defaultConfig { applicationId = "com.ritmada.translatorime"; minSdk = 26; targetSdk = 34
      versionCode = 1; versionName = "1.0"
      val groqKey = (project.findProperty("GROQ_KEY") as String?) ?: ""
      buildConfigField("String", "GROQ_KEY", "\"$groqKey\"") }
    buildFeatures { buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" } }
  dependencies { implementation("com.squareup.okhttp3:okhttp:4.12.0") }

## gradle/wrapper/gradle-wrapper.properties
distributionUrl=https\://services.gradle.org/distributions/gradle-8.7-bin.zip
(Note: do NOT include binary gradle-wrapper.jar; workflow uses gradle/actions/setup-gradle@v3
 or downloads wrapper. Simpler: workflow runs `gradle assembleDebug` after setup-gradle.)

## .github/workflows/build.yml
name: build-apk
on:
  push:
    branches: [ main ]
  workflow_dispatch:
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: '17' }
      - uses: android-actions/setup-android@v3
      - uses: gradle/actions/setup-gradle@v3
      - name: Build debug APK
        env:
          GROQ_KEY: ${{ secrets.GROQ_KEY }}
        run: gradle :app:assembleDebug -PGROQ_KEY="${GROQ_KEY}"
      - uses: actions/upload-artifact@v4
        with:
          name: translator-ime-debug
          path: app/build/outputs/apk/debug/app-debug.apk

## .gitignore
.gradle/
build/
app/build/
local.properties
*.iml
.idea/
.env
*.keystore
*.jks

## README.md must include
1. What it is (custom IME translator keyboard).
2. Build on GitHub Actions: push repo -> Actions tab -> download artifact app-debug.apk.
3. Set GROQ_KEY secret in repo Settings -> Secrets and variables -> Actions.
4. Install APK on phone -> Settings -> System -> Languages & input -> On-screen keyboard -> enable "R Translator".
5. Usage: pick target with "→ <lang>", type Hinglish, tap TRANSLATE.
6. Local fallback note: if BuildConfig.GROQ_KEY empty, translate button shows nothing/logs; rebuild with -PGROQ_KEY=...
7. Add languages by editing targets list in TranslatorIME.kt.

## PHASES (strict order, print PHASE DONE after each)
PHASE 1 — scaffold tree, gradle files, .gitignore, settings
PHASE 2 — AndroidManifest.xml, res/xml/method.xml, res/values/strings.xml
PHASE 3 — TranslatorApi.kt + TranslatorIME.kt full implementation
PHASE 4 — .github/workflows/build.yml + README.md
PHASE 5 — static self-check: grep for package names, verify BuildConfig usage, verify no hardcoded gsk_ key, print FINAL REPORT — files: <list> | checks: <summary>
