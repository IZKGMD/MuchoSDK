# Cocos2d compatibility layer

The first native API is deliberately discovery-only. It searches for exported C++ names in an already loaded Cocos2d library. It does not attach to a game process, invoke Cocos2d methods, patch binaries, or guess class layouts. Export availability alone does not establish a compatible ABI. No export is a reason to disable the related feature, not to crash.

Analyze a legitimately obtained APK on Linux (Python 3 and binutils):

    python3 tools/inspect_cocos.py game.apk

Host tests use a synthetic Cocos2d fixture with deliberately missing methods. The Android CI compiles four native ABIs with minimum Android API 23; this is not a statement about supported GD versions. A verified loader and real-device compatibility tests remain required.