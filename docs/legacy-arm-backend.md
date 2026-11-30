# Legacy ARM backend — milestone 1

Goal: GD 1.0 through 2.209, including ARM64-only Android devices.

The 0.7.1 preview uses the official Armbat v0.1.5 external application
(package dev.armbat) for ARM32 launch experiments. Upstream license:
Apache-2.0. Source: https://github.com/dima-xd/armbat/tree/v0.1.5.
The inspected current upstream commit is 620e098d480a5076a73915743b263ea0dd3abaaa.
No upstream code or game APK is redistributed in this milestone.

The upstream exported MainActivity handles ACTION_VIEW with
application/vnd.android.package-archive and a content URI. The SDK sends
only the selected document with a read grant after preflight. It does not
silently install an APK, request all-files access, use protection bypasses,
or pretend that dispatch is a completed guest launch. Armbat itself requires
shared-storage setup; it can replace a previously imported version of the
same package. Back up its saves before testing a different game version.

The local GD 1.81 archive was inspected:
- APK SHA-256 82a4d00a94c0a62144315083f4ddc70d02bf673cd0ea7802e5550ead8c4b34a6
- armeabi ELF32 ARM engine SHA-256 8ec3d9a1e16013a099a536177431c06762f95b7a1513c4db6e739b46dffdc931
- armeabi-v7a ELF32 ARM engine SHA-256 cfb51b140a65bedba0cb95de1b8255561aa9c7cdca9101f93ac253aa64b74540
- x86 also exists (not the target of this backend).
- Both ARM engines export renderer nativeInit/nativeRender, CCDirector::sharedDirector,
  CCLabelBMFont::create, CCNode::addChild and the MenuLayer vtable.
- CCDirector::getRunningScene is not exported under the expected symbol;
  an ARM32-specific adapter is required. The AArch64 2.209 offset and calling
  conventions must not be reused.

Device acceptance: import original GD 1.81 or GD 1.0, tap its card in Armbat,
check main menu, audio, touch, gameplay and return to library. On failure,
collect Armbat's guest/runtime log from its logs directory after reviewing it
for personal paths and data. No native guest execution has been verified here.
GD 1.0 APK was not available in the active workspace. Next: a pinned Armbat
source integration and guest-side render callback/ABI adapter, then native
MuchoSDK menu. Modern 2.209 backend is unchanged.
