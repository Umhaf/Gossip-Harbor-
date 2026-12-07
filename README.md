# Harbor Merge — original Android merge game

Standalone merge game. All data (energy, gems, tokens, board) is saved locally on the device.

## Build APK from your phone (GitHub Actions)
1. Upload this whole folder to a new GitHub repository (keep the folder structure).
2. Open the Actions tab -> "Build APK" -> Run workflow.
3. When it finishes, download the artifact "harbor-style-test-apk", extract it, and install app-debug.apk.

## Build with Android Studio
Open this folder, let Gradle sync, then Build > Build APK(s).
Requires JDK 17+, Android SDK Platform 35.
