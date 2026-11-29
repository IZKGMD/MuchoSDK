# MuchoSDK

One SDK. Every Version.

Android launcher developer preview (0.2.0). The long-term goal is a version-independent Geometry Dash modding SDK. This preview inspects user-provided APKs and launches an already installed game. It does not inject mods, install games, or guarantee cross-version compatibility.

## Android build

Open Actions → Android launcher APK → Run workflow, then download the MuchoSDK-Launcher-Android artifact when the job succeeds.

Build locally with JDK 17, Android SDK 35 and Gradle 8.9: from launcher/android run gradle :app:assembleDebug.

Game APKs are not included. Native runtime integration remains a separate development milestone within this repository.
