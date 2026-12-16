# InkVault — Encrypted Android Notebook

**InkVault** is a native Kotlin + Jetpack Compose + Material 3 offline-first notebook built for Android 8.0+ (minSdk 26) through Android 16 (targetSdk 36).

---

## Key Features
- **Rich Writing Studio**: Bold, italic, underline, strikethrough, H1–H3 headings, bullet & numbered lists, interactive checklists with drag-and-drop reordering, quotes, code blocks, live Markdown preview, undo/redo, and 2.5s auto-save.
- **Organization**: Nested notebooks/folders, multi-tags, pin, favorite, archive, trash/restore, sort by date/title/custom drag-and-drop order, and FTS4 full-text search with notebook, tag, date, and attachment-type filters.
- **Media, Reminders & Widget**: Zero-permission Photo Picker images, app-private voice memo recording/playback, SAF file attachments, voice-to-text dictation, scheduled notification reminders (`AlarmManager`), and a Jetpack Glance home screen widget.
- **Export, Import & Share**: Export notes as **PDF**, **TXT**, **Markdown (.md)**, and **DOCX**, import `.txt`/`.md`, share as Text/PDF/PNG Image, and receive shared text/images from other apps.
- **Personalization**: Light, Dark, and pure **AMOLED Black** modes, 12+ preset palettes, custom RGB color picker, Material You dynamic color, 8 bundled Google Fonts (including **Noto Nastaliq Urdu** & **Noto Naskh Arabic**), font size & line spacing sliders.
- **95+ Languages + RTL**: Independent in-app language switcher supporting 95+ languages including **Urdu (`ur`)**, **Roman Urdu (`ur-Latn`)**, **Arabic (`ar`)**, and **Persian (`fa`)** with automatic RTL layout mirroring.
- **Optional Gemini AI Assistant**: Summarize, rewrite, expand, fix grammar, translate, generate titles/tags, extract to-do checklists, and Q&A with 8 writing styles (`Formal`, `Casual`, `Professional`, `Creative`, `Academic`, `Friendly`, `Persuasive`, `Concise`).

---

## Security & Data Safety Measures
1. **Encrypted Room Database (SQLCipher)**: All notes, notebooks, tags, and version snapshots live inside a SQLCipher-encrypted SQLite database whose 256-bit passphrase is randomly generated and wrapped with **Android Keystore AES-256-GCM**.
2. **Per-Note Encryption**: Locking an individual note encrypts its content and checklist with **PBKDF2-HMAC-SHA256** (120,000 iterations) + **AES-256-GCM** and wipes plaintext from the database row.
3. **App Lock & Anti-Tampering**: Supports PIN/password lock, hardware **BiometricPrompt**, inactivity auto-lock timeout, and `FLAG_SECURE` screenshot/screen-recording protection.
4. **Zero Hardcoded Secrets & Strict Network Isolation**: No API keys are shipped in source code. The user's Gemini API key is stored encrypted via Android Keystore, and network requests occur **only** when the user explicitly triggers an AI action.
5. **Input Validation & Path Confinement**: `InputSanitizer` strips control characters, validates lengths/formats, and confines imported attachments & backup extractions inside `filesDir`.
6. **Encrypted `.zip` Backups**: Local and Google Drive (SAF) backups package the database and attachments into a password-encrypted AES-256-GCM archive (`manifest.json` + `vault.enc`), with WorkManager scheduled backups and retention pruning.

---

## Building the APK

### Option 1: Android Studio
1. Open the project root in **Android Studio** (Ladybug / Meerkat or newer with JDK 17+).
2. Let Gradle sync the dependencies from `gradle/libs.versions.toml`.
3. Select **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.
4. Locate the output APK at `app/build/outputs/apk/debug/app-debug.apk` (or use **Build -> Generate Signed App Bundle / APK** for release).

### Option 2: GitHub Actions
A ready-to-run workflow is included at `.github/workflows/android-build.yml`.
1. Push the repository to GitHub (`main` or `master`).
2. GitHub Actions automatically sets up JDK 17, runs `./gradlew :app:testDebugUnitTest`, builds `./gradlew :app:assembleDebug`, and uploads `InkVault-debug-apk` as a downloadable workflow artifact.

---

## How to Add a New Language
1. Create `app/src/main/res/values-<bcp47_code>/strings.xml` (e.g., `values-fr/strings.xml`, or `values-b+ur+Latn/strings.xml` for script tags) with translated strings from `res/values/strings.xml`.
2. Add `<locale android:name="<bcp47_code>" />` to `app/src/main/res/xml/locales_config.xml`.
3. Add a `LanguageOption` entry in `app/src/main/java/com/example/localization/SupportedLanguages.kt` (set `isRtl = true` if right-to-left).

---

## Testing Notes
- Run all JVM & Robolectric unit tests via:
  ```bash
  ./gradlew :app:testDebugUnitTest
  ```
- Coverage includes `NoteRepositoryAndSecurityTest` (Room CRUD, archive/trash/restore, per-note AES-GCM encryption, FTS4 search, version history, path traversal confinement, undo/redo, rich formatting) and `ViewModelsUnitTest` (sorting & pin priority, Markdown/checklist import parsing, 95+ language & RTL checks).
