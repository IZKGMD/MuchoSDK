# Debugging the Android launcher

Open MuchoSDK, select the game in Games and launch it. Return to MuchoSDK and open Debug. Copy or share the report manually. The report is stored locally and not uploaded automatically.

GAME_SELECTED identifies the selected package. NATIVE_PROBE reports the launcher process only. INTENT_SENT means Android accepted the launch request, not that the game initialized. GAME_HOST and MENU_HOOK are explicitly unimplemented. Cocos2d found in a file is not a runtime hook.

On a local emulator connected to ADB, run: adb logcat -d -s MuchoSDK:I

The debug report does not collect credentials, device identifiers, or arbitrary logcat output. The game remains unmodified.
