# Experimental hosted launch

MuchoSDK 0.4.1 adds a legacy host for Android API 23–27 in a private x86 process. The game APK remains installed and unchanged. The host reads the chosen package, records the SHA-256 and validates required JNI exports in an x86 shared ELF, copies its libraries and creates a private transient DEX cache with a render-thread probe and APK-path redirect. A private Activity instrumentation bridge creates the original activity in the host process and adds the game's resources. This is an experimental compatibility bridge, not Geode's exact implementation or a universal Android host.

Use Games → Launch with MuchoSDK (GD 1.81 x86). No APK signing, patching of the installed APK, or reinstall is needed. Game state is in the host's own sandbox, not the original app. Three stored engine builds have been statically inspected. Unknown fingerprints require explicit experimental launch consent and the same structural checks. No fingerprint is proof of runtime compatibility. Other versions and Android versions fail closed. The process may need to be stopped between sessions. No game-process test has been performed in CI. Logcat: MuchoSDK.Host and MuchoSDK.Game.

The frame probe is diagnostic only. No in-game menu or arbitrary mod execution is claimed. The separate normal launch path remains available.
