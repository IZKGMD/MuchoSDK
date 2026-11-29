# MuchoSDK

One SDK. Every Version.

Developer preview 0.3.0. Android launcher with installed-game selection, APK inspection including Cocos2d ELF dynamic exports, a local mod metadata registry, and bundled native Cocos2d discovery for four Android architectures.

This is not yet an in-game mod loader: the game is launched in its original process, the mod registry stores metadata only, and the Cocos2d probe reports the current process. No arbitrary code is executed. A version-specific game host and verified UI hooks remain unimplemented.

Build: Actions → Android launcher APK. No game APKs are included. MIT.
