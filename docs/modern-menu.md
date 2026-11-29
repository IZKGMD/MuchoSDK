# Modern native menu prototype

This branch adds an original MuchoSDK menu component for the game's Cocos2d scene graph.
The temporary test backend is Geode SDK 6.1.0, whose Android bindings target GD 2.2091.
This is NOT an independent MuchoSDK game host, and the user's exact GD 2.209 APK
has not been verified. It does not modify or distribute the game's APK.

The module attaches a button to MenuLayer and opens a native FLAlertLayer showing
discovered mod IDs from the backend. It is a read-only menu preview, not a complete
mod manager. No Android overlay, external Activity or ordinary launch Intent is
used to implement the button.

CI builds an Android64 .geode module and verifies the ELF machine and 16 KiB LOAD
alignment. The runtime acceptance test requires a supported game, the matching
Geode backend, and a real device: see the button, tap it, dismiss it, leave the
menu, return, and verify no duplicate node or crash. Android 17 remains unverified.
The standalone MuchoSDK Modern Host is still required for the final two-APK goal.
