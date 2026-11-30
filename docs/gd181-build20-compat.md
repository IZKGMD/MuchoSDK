# GD 1.81 build 20 — second ARMv7 fingerprint

0.8.3 accepts a second locally supplied GD 1.81 engine for the diagnostic smoke probe. The uploaded APK matched the previously reported fingerprint exactly.

- APK SHA-256: 7baa62e237f7b1ed7a966e13e8c4a306a069b2e3243b44b69b6b32a8798c4594
- lib/armeabi-v7a/libcocos2dcpp.so SHA-256: 1be5bda845ee019844cc9c2994204f103d89d5106c04532faef38157e2033739
- classes.dex SHA-256: c3cff2a5764d1865c78e7b95823e69abd6e20a5b8a1143c74ddcc367859d049d
- ELF32 little-endian ARM EABI5 ET_DYN, with exported nativeInit, nativeRender, nativeSetApkPath, CCDirector::sharedDirector, CCNode::addChild, CCLabelBMFont::create and MenuLayer vtable.
- Original renderer onDrawFrame(GL10): invoke-static nativeRender()V, return-void. The existing staged DEX callback should match exactly once; it is checked again at runtime after upstream DEX preparation.
- No game binaries are committed. The original accepted engine remains supported. Unknown hashes, versions and ABIs still fail closed. ARM32 smoke execution and native UI are not yet verified.

Install the integrated APK, launch the previously imported GD 1.81, return to MuchoSDK and export the latest report. GUEST_CODE_CONFIRMED is the target, not merely a successful game launch.
