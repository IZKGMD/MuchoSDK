# GD 1.81 ARMv7 smoke probe (0.8.1 experimental)

This milestone adds a host Java callback immediately after the original guest Cocos2d nativeRender, on a separate read-only staged DEX. The original APK and the upstream DEX cache are untouched. Only GD 1.81 versionCode 20 with the inspected ARMv7 engine SHA-256 cfb51b140a65bedba0cb95de1b8255561aa9c7cdca9101f93ac253aa64b74540 is instrumented. Other builds launch normally. A failed DEX preflight falls back to the original guest dex.

After the first 60 returned render calls, the callback attempts to map one bundled ARM32 smoke ELF through GuestNatives.load, not the ARM64 host linker. It has no game calls or imported third-party code. No arbitrary .mucho modules or ARM32 menu are enabled yet. The modern payload remains pinned and unchanged.

Device acceptance: install this experimental APK, grant the integrated legacy library its required storage permission, import the known GD 1.81 APK, launch and enter the menu. Collect logcat (MuchoSDK.Legacy and Armbat):
- PROBE_PREPARED, FIRST_GUEST_FRAME
- GUEST_SMOKE_LOAD_BEGIN, then Armbat JNI_OnLoad: ...libmucho_legacy_smoke.so=0x00010006
- GUEST_SMOKE_LOAD_RETURNED (this alone does not prove JNI_OnLoad ran).
- Check that gameplay, audio, touches, exit and subsequent launch still work.

If any stage fails, use the previous 0.8.0 build; a native runtime crash cannot be caught by Java. Private diagnostic cache may be cleared with the application's cache settings. CI checks bytecode instrumentation and the ARM32 ELF, not physical-device execution.
