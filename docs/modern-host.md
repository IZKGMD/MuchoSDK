# Modern host preflight (0.4.2)

On Android 11+ choose Games → Modern ARM64 compatibility test → installed GD. The test reads the installed base and split APKs, checks ARM64 ELF headers and selected JNI/Cocos2d exports, reports process architecture and page size, and tries the public ResourcesLoader API in a separate process. No engine code is executed. No original package is changed and no data is sent automatically. Share the report manually.

This is the first modern-host milestone, not a gameplay launch path. The full native engine host, Cocos2d lifecycle bridge and mod UI are still unimplemented. Existing legacy x86 host is unchanged. Android 17 runtime testing is pending.
