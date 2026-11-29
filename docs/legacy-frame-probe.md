# Legacy Cocos2d render-thread probe

This is an optional integration experiment for a local test copy of a legitimately obtained legacy APK. It is not the planned self-hosting launcher, not a general APK mod installer, and not a finished mod loader. No original game APK is stored in the repo.

The existing launcher starts the game in a separate process; its logs cannot establish game-process access. This experiment instead registers a single JNI callback after the legacy renderer's nativeRender call in an authorized test build. The callback reports real Cocos2d exports from inside that process. No game method is invoked and no GUI is drawn yet.

The script takes an already decoded copy (apktool), verifies the expected renderer shape and native-library architecture, and refuses unexpected inputs. Obtain the SDK's native libraries from the Native Cocos2d SDK CI artifacts; organize them as ABI/libmucho_cocos.so. Run:

    python tools/legacy_frame_probe.py decoded-test-copy sdk-libs

Rebuild and sign the test copy using your own test key. Use a disposable emulator with backed-up saves; do not remove signature protections or overwrite the original game. Do not redistribute modified game packages. Logcat tag: MuchoSDK.Game.

Actual GD 1.81 renderer signatures have not yet been verified. The final design remains an independent launcher host, not modifying every APK.
