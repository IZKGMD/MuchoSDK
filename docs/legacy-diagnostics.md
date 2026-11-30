# Legacy ARM32 diagnostics (0.8.2)

Open MuchoSDK → Games → Open Legacy library, run GD 1.81, return to MuchoSDK. Games and Debug show the latest ARM32 status. Last ARM32 report displays a selectable snapshot; Export logs (Download) saves it via MediaStore to Download/MuchoSDK. Completed/skipped/failed diagnostic sessions also attempt automatic export. If a native crash interrupts the session, the latest pre-crash snapshot is still available in the launcher for manual export. No root, ADB, extra storage permission, or shared Armbat logs directory is needed for the private diagnostic report.

The private report is an atomic snapshot from the :arm32 process and includes timestamp, API, ABIs, version/engine preflight, renderer and guest loader states. It does not export the entire Armbat log. GUEST_CODE_CONFIRMED requires the exact session module path and JNI_OnLoad return value 0x00010006 in the flushed native runtime log; LOAD_RETURNED_UNVERIFIED is explicitly not proof. The native log may be private, disabled, rotated, or unavailable. Automatic export is best effort; manual export remains available. Original APK and modern payload unchanged. CI does not test physical device execution or MediaStore behavior.

The smoke probe remains restricted to the known GD 1.81 ARMv7 fingerprint. This is not the in-game menu or a general ARM32 mod loader.
