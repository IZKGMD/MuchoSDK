# Local legacy APK preparation (experimental)

MuchoSDK 0.3.2 can prepare a separate test APK from a user-supplied, authorized GD 1.81/versionCode 20 single-dex APK. The original is not overwritten. Input and output stay local to the device. The generated APK uses a local AndroidKeyStore test key, not the game's original signature. Do not install over existing saves or redistribute the output. Use a disposable emulator.

Games → Prepare legacy test APK (FrameProbe) → choose input → choose distinct output. A successful report means output signature verification passed. FrameProbe only logs in-game Cocos2d availability; no menu is drawn. Real GD runtime and on-device signing still require verification.

Source: original MuchoSDK code; external dexlib2 and apksig libraries are Gradle dependencies.
