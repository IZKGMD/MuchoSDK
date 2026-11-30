#!/usr/bin/env python3
"""Compose the pinned upstream ARM32 host and MuchoSDK into one Android app.
Run only against a fresh checkout. Original sources and APKs stay unchanged.
"""
import argparse
import hashlib
import pathlib
import shutil
import subprocess
import xml.etree.ElementTree as ET
import zipfile

ARMBAT_COMMIT = "cd8aa37bfc243ec54274f57b70b1607cfedc0193"
ARMBAT_SHA = "3af479bf4e9a88ced76a4f0a5b7d4a3e99927fe7dd86232e16bc1c0300f32c43"
MUCHO_SHA = "9d5a43c5c5a4ed7ce10e23ad791047b292dc2a6ef4adcef8f0d2037ce32e07da"
APP_ID = "space.muchogdps.sdk"
ANDROID = "{http://schemas.android.com/apk/res/android}"
TOOLS = "{http://schemas.android.com/tools}"
ET.register_namespace("android", ANDROID[1:-1])
ET.register_namespace("tools", TOOLS[1:-1])

def replace(path, old, new):
    s = path.read_text(encoding="utf-8")
    if s.count(old) != 1:
        raise ValueError(f"Unexpected upstream source: {path}: {old[:100]}")
    path.write_text(s.replace(old, new, 1), encoding="utf-8")

def sha(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()

def checked_copy(z, name, target):
    data = z.read(name)
    if not data:
        raise ValueError(f"Empty input: {name}")
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(data)

def compose(mucho, upstream, armbat_apk, mucho_apk):
    if subprocess.check_output(["git","-C",str(upstream),"rev-parse","HEAD"],text=True).strip() != ARMBAT_COMMIT:
        raise ValueError("Unexpected Armbat revision")
    if sha(armbat_apk) != ARMBAT_SHA or sha(mucho_apk) != MUCHO_SHA:
        raise ValueError("Pinned release SHA-256 mismatch")
    a = upstream / "app"
    src = a / "src/main"
    java = src / "java/dev/armbat"
    sdk = mucho / "launcher/android/app/src"
    shutil.copytree(sdk / "main/java/space", src / "java/space")
    shutil.copytree(sdk / "test/java/space", a / "src/test/java/space", dirs_exist_ok=True)
    # Keep original modern host ABI byte-for-byte, no JNI symbol renaming.
    with zipfile.ZipFile(armbat_apk) as z:
        for lib in ("libarmbat_jni.so", "libguestsdk.so"):
            checked_copy(z, "lib/arm64-v8a/"+lib, src/"jniLibs/arm64-v8a"/lib)
        checked_copy(z, "assets/guestplatform.dex", src/"assets/guestplatform.dex")
    with zipfile.ZipFile(mucho_apk) as z:
        checked_copy(z, "lib/arm64-v8a/libmucho_cocos.so",src/"jniLibs/arm64-v8a/libmucho_cocos.so")
        for entry in z.namelist():
            if entry in ("assets/catalog.json","assets/frame-probe.dex","assets/modern-bridge.dex") or (
                entry.startswith(("assets/probe-libs/","assets/modern-libs/")) and entry.endswith(".so")
            ):
                # Exact path pattern: never extract arbitrary ZIP filenames.
                parts = entry.split("/")
                if len(parts) not in (2,4) or any(p in ("",".","..") for p in parts):
                    raise ValueError("Unexpected MuchoSDK asset path")
                checked_copy(z,entry,src/entry)
    for asset in ("catalog.json","frame-probe.dex","modern-bridge.dex","modern-libs/arm64-v8a/libmucho_modern.so",
                  "modern-libs/arm64-v8a/mucho-demo.so"):
        if not (src/"assets"/asset).is_file():
            raise ValueError(f"Missing original SDK asset {asset}")

    # Reuse the official native engine and platform dex, and compile Kotlin/Java
    # normally in AGP. No APK dex merging, no native library name changes.
    gradle=a/"build.gradle.kts"
    s=gradle.read_text()
    start=s.index("        externalNativeBuild {\n")
    end=s.index("\n    compileOptions {",start)
    s=s[:start]+"    }\n"+s[end:]
    s=s.replace('applicationId = "dev.armbat"','applicationId = "space.muchogdps.sdk"')
    s=s.replace("targetSdk = 36","targetSdk = 35")
    s=s.replace("versionCode = 6","versionCode = 36")
    s=s.replace('versionName = "0.1.5"','versionName = "0.9.2-legacy-studio"')
    s=s.replace('            applicationIdSuffix = ".debug"\n','')
    s=s.replace('            useLegacyPackaging = false','            useLegacyPackaging = false\n            keepDebugSymbols += setOf("**/libarmbat_jni.so", "**/libguestsdk.so", "**/libmucho_cocos.so")')
    s=s.replace('    packaging {\n','    packaging {\n        resources { excludes += setOf("META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/DEPENDENCIES") }\n',1)
    s=s.replace('    compileOnly(files(hiddenPlatformStubs))','    compileOnly(files(hiddenPlatformStubs))\n    implementation("org.smali:dexlib2:2.5.2")\n    implementation("com.android.tools.build:apksig:2.3.0")\n    testImplementation("org.json:json:20240303")',1)
    # The exact release already contains the compiled guest platform shim.
    s=s.replace('tasks.named("preBuild").configure {\n    dependsOn(dexGuestPlatform)\n}', '')
    if "externalNativeBuild {" in s or "applicationIdSuffix" in s or "dependsOn(dexGuestPlatform)" in s:
        raise ValueError("Unexpected Gradle integration")
    gradle.write_text(s)

    # The old Armbat process may terminate itself when a guest closes.
    # Scope its Application initialization and service to :arm32 only.
    replace(java/"ArmbatApp.kt","        super.onCreate()\n","        super.onCreate()\n        if (!android.app.Application.getProcessName().endsWith(\":arm32\")) return\n")
    # Instrument only the staged, fingerprint-verified GD 1.81 dex. The callback
    # is a host Java class, and the module is loaded by Armbat's guest linker.
    replace(java/"GuestLauncher.kt", "val dexFiles = GuestDex.prepare(", "val originalDexFiles = GuestDex.prepare(")
    replace(java/"GuestLauncher.kt", "        if (dexFiles.isEmpty()) {", """        val dexFiles = space.muchogdps.sdk.LegacyFrameProbe.prepare(host, apkPath, originalDexFiles, { path ->
            GuestNatives.load(path)
        }, {
            ArmbatLog.flush()
            ArmbatLog.path()
        })
        if (dexFiles.isEmpty()) {""")
    replace(java/"GuestLauncher.kt", "        // The screen the guest is going to draw on is fixed here,", "        space.muchogdps.sdk.LegacyFrameProbe.bindGuestLoader(loader)\n        // The screen the guest is going to draw on is fixed here,")
    replace(java/"GuestStorage.kt",'private const val FOLDER = "armbat"','private const val FOLDER = "muchosdk-legacy"')
    replace(java/"GuestPendingIntents.kt","MainActivity::class.java.packageName","BuildConfig.APPLICATION_ID")
    replace(java/"Silence.kt","fun plan(packageName: String): Plan? = parse(effective(packageName) ?: return null)","fun plan(packageName: String): Plan? = null")
    # Disable editing protection-suppression rules in our launcher as well.
    replace(java/"MainActivity.kt","onSilence = { screen = Screen.SilenceEdit(current.app) },","onSilence = { },")
    # Explicitly prevent embedded upstream self-updater from offering a different app.
    replace(java/"Updates.kt",'get() = BuildConfig.APPLICATION_ID == "dev.armbat"','get() = false')
    replace(java/"GuestService.kt",'.setContentTitle("Armbat")','.setContentTitle("MuchoSDK Legacy")')

    mj=src/"java/space/muchogdps/sdk"
    replace(mj/"MuchoComponentFactory.java","extends AppComponentFactory","extends androidx.core.app.CoreComponentFactory")
    bridge=mj/"ArmbatBridge.java"
    replace(bridge,'static final String PACKAGE="dev.armbat";','static final String PACKAGE="space.muchogdps.sdk";')
    replace(bridge,"return a.getPackageManager().getLaunchIntentForPackage(PACKAGE);","return new Intent().setClassName(PACKAGE,\"dev.armbat.MainActivity\").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);")
    replace(bridge,'.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);','.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);')
    main=mj/"MainActivity.java"
    replace(main,"0.7.1 LEGACY ARM32 PREVIEW","0.9.2 LEGACY STUDIO")
    replace(main,"Legacy ARM32 • external compatibility backend","Legacy ARM32 • integrated backend")
    replace(main,"Import old GD APK into Armbat","Import old GD APK")
    replace(main,"Open Armbat library","Open Legacy library")
    replace(main,"Experimental launch only. No in-game MuchoSDK on ARM32 yet. Armbat keeps its own game saves.","GD 1.81 native menu preview. Legacy saves remain separate.")
    s=main.read_text()
    start=s.index("    private boolean ensureLegacyBackend(){")
    end=s.index("    private void openLegacyBackend(){",start)
    s=s[:start]+"""    private boolean ensureLegacyBackend(){
        return ArmbatBridge.supported();
    }
"""+s[end:]
    s=s.replace("Armbat imports the file into its own library; tap the game there to start. Importing another version of the same package can replace Armbat's existing archive.","The integrated runtime imports the file into /sdcard/muchosdk-legacy. Tap the game there to start. It needs its own storage permission; old external Armbat saves remain separate. Importing another version of the same package may replace the archive.")
    s=s.replace("Import into Armbat","Import into Legacy library")
    main.write_text(s)

    # Start with upstream manifest, remove its public launcher and import filters,
    # combine original MuchoSDK activity declarations with fully qualified names.
    manifest=src/"AndroidManifest.xml"
    tree=ET.parse(manifest)
    root=tree.getroot()
    app=root.find("application")
    app.set(ANDROID+"name","dev.armbat.ArmbatApp")
    app.set(ANDROID+"label","MuchoSDK")
    app.set(ANDROID+"appComponentFactory",APP_ID+".MuchoComponentFactory")
    app.set(TOOLS+"replace","android:appComponentFactory")
    app.set(ANDROID+"allowBackup","false")
    # Do not carry unrelated guest camera, microphone, location or install permissions.
    keep={"INTERNET","ACCESS_NETWORK_STATE","WAKE_LOCK","VIBRATE","ACCESS_WIFI_STATE",
          "CHANGE_WIFI_MULTICAST_STATE","MODIFY_AUDIO_SETTINGS","MANAGE_EXTERNAL_STORAGE",
          "FOREGROUND_SERVICE","FOREGROUND_SERVICE_SPECIAL_USE","POST_NOTIFICATIONS"}
    for perm in list(root.findall("uses-permission")):
        if perm.get(ANDROID+"name","").split(".")[-1] not in keep:
            root.remove(perm)
    for tag in ("activity","service"):
        for component in app.findall(tag):
            n=component.get(ANDROID+"name")
            if n.startswith("."):
                component.set(ANDROID+"name","dev.armbat"+n)
            component.set(ANDROID+"process",":arm32")
            component.set(ANDROID+"exported","false")
            if tag=="activity":
                component.set(ANDROID+"taskAffinity",APP_ID+".arm32")
                for flt in list(component.findall("intent-filter")):
                    component.remove(flt)
    old=ET.parse(sdk/"main/AndroidManifest.xml").getroot()
    queries=old.find("queries")
    for p in list(queries.findall("package")):
        if p.get(ANDROID+"name")=="dev.armbat":
            queries.remove(p)
    root.insert(0,queries)
    for activity in old.find("application").findall("activity"):
        n=activity.get(ANDROID+"name")
        if n.startswith("."):
            activity.set(ANDROID+"name",APP_ID+n)
        app.append(activity)
    tree.write(manifest,encoding="utf-8",xml_declaration=True)
    notices=src/"assets/third-party/armbat"
    notices.mkdir(parents=True,exist_ok=True)
    for name in ("LICENSE","NOTICE"):
        shutil.copyfile(upstream/name,notices/name)
    (notices/"MUCHOSDK-INTEGRATION.txt").write_text(
        "Armbat 0.1.5 (Apache-2.0), commit "+ARMBAT_COMMIT+"\n"
        "https://github.com/dima-xd/armbat/tree/"+ARMBAT_COMMIT+"\n"
        "MuchoSDK integration changes: app identity, process isolation, independent save directory, "
        "internal launch routing, disabled upstream updater and protection suppression, reduced permissions.\n"
        "Native runtime and guest platform dex are unchanged from the verified upstream APK.\n"
        "Source and component provenance: see upstream NOTICE.\n")
    print("Integrated source prepared; device launch remains unverified.")

if __name__=="__main__":
    parser=argparse.ArgumentParser()
    for arg in ("mucho","upstream","armbat_apk","mucho_apk"):
        parser.add_argument(arg,type=pathlib.Path)
    args=parser.parse_args()
    compose(*(getattr(args,k).resolve() for k in ("mucho","upstream","armbat_apk","mucho_apk")))
