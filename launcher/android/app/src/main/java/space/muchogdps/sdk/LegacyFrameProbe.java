package space.muchogdps.sdk;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.util.Log;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Host-side diagnostic only. Never loads user modules or uses host dlopen for ARM32. */
public final class LegacyFrameProbe {
    private static final String TAG = "MuchoSDK.Legacy";
    private static final AtomicInteger frames = new AtomicInteger();
    private static volatile Runnable pending;
    private static volatile LegacyReport report;
    private static volatile ClassLoader guestLoader;
    private static volatile java.lang.reflect.Method uiTick;
    private static boolean uiRequested;
    private static boolean uiAttached;
    private static volatile boolean uiReady;
    private static volatile Runnable uiAction;
    private static int uiFrames;
    private static java.lang.reflect.Method modTick;
    private static LegacySongService songService;
    private static String songEndpoint="";
    private static List<File> modFiles=Collections.emptyList();
    private static Consumer<String> modLoad;
    public static void bindGuestLoader(ClassLoader loader) { guestLoader=loader; }
    private LegacyFrameProbe() {}

    public static List<File> prepare(Context host, String apkPath, List<File> dexFiles, Consumer<String> guestLoad, Supplier<String> nativeLog) {
        pending = null;
        frames.set(0);
        modTick=null;modFiles=Collections.emptyList();modLoad=null;
        if(songService!=null)songService.close();songService=null;songEndpoint=LegacySongApi.get(host);
        guestLoader=null;uiTick=null;uiAction=null;uiRequested=false;uiAttached=false;uiReady=false;uiFrames=0;
        final LegacyReport session = new LegacyReport(host);
        report = session;
        session.record("PREFLIGHT", "Inspecting selected guest", false);
        File patched = null, module = null;
        try {
            PackageInfo info = host.getPackageManager().getPackageArchiveInfo(apkPath, 0);
            if (info == null || !"1.81".equals(info.versionName) || info.versionCode != 20) {
                session.record("PROBE_SKIPPED", "Expected GD 1.81 versionCode 20; found "+
                    (info == null ? "unreadable manifest" : info.versionName+" / "+info.versionCode), true);
                return dexFiles;
            }
            LegacyArmArchive archive = LegacyArmArchive.inspect(new File(apkPath));
            session.record("ENGINE_INSPECTED", "ABI="+archive.abi+" SHA256="+archive.engineSha256, false);
            if (!LegacyProbeCompatibility.supports(info.versionName,info.versionCode,archive.abi,archive.engineSha256)) {
                Log.i(TAG, "PROBE_SKIPPED: unknown GD 1.81 ARMv7 engine");
                session.record("PROBE_SKIPPED","Unknown engine fingerprint; unmodified guest launch",true); return dexFiles;
            }
            uiRequested=LegacyProbeCompatibility.supportsUi(archive.engineSha256) && LegacyUiSettings.enabled(host);
            session.record("UI_PREFLIGHT",uiRequested?"Native Cocos2d menu enabled":"Smoke only; menu disabled or engine not audited",false);
            int at = -1;
            for (int i = 0; i < dexFiles.size(); i++) {
                String name = dexFiles.get(i).getName();
                if ("classes.dex".equals(name)) {
                    if (at >= 0) throw new IOException("Duplicate primary dex");
                    at = i;
                } else if (name.matches("classes[0-9]+\\.dex")) throw new IOException("Unexpected multidex game");
            }
            if (at < 0) throw new IOException("No primary dex");
            byte[] data;
            try (InputStream in = new FileInputStream(dexFiles.get(at))) { data = LegacyFramePatch.patch(in,uiRequested); }
            // Do not edit upstream cache or APK. Mark DEX read-only before writing.
            File root = new File(host.getCodeCacheDir(),"mucho-legacy-probe");
            if (!root.isDirectory() && !root.mkdirs() && !root.isDirectory()) throw new IOException("Cache unavailable");
            File staging = new File(root, UUID.randomUUID().toString());
            if (!staging.mkdir()) throw new IOException("Cannot create session");
            patched = new File(staging,"classes.dex");
            try (FileOutputStream out = new FileOutputStream(patched)) {
                if (!patched.setReadOnly()) throw new IOException("Cannot mark DEX read-only");
                out.write(data); out.getFD().sync();
            }
            module = new File(staging,"libmucho_legacy_smoke.so");
            try (InputStream in = host.getAssets().open("legacy-probe/libmucho_legacy_smoke.so");
                 FileOutputStream out = new FileOutputStream(module)) {
                if (!module.setReadOnly()) throw new IOException("Cannot mark probe read-only");
                byte[] b = new byte[4096]; int n; long total = 0;
                while ((n = in.read(b)) != -1) {
                    total += n; if (total > 1024 * 1024) throw new IOException("Probe too large");
                    out.write(b,0,n);
                }
                if (total < 52) throw new IOException("Probe incomplete");
                out.getFD().sync();
            }
            final String path = module.getAbsolutePath();
            final String uiPath;
            if(uiRequested){
                File uiFile=new File(staging,"libmucho_legacy_menu.so");
                try(InputStream in=host.getAssets().open("legacy-probe/libmucho_legacy_menu.so");
                    FileOutputStream out=new FileOutputStream(uiFile)){
                    if(!uiFile.setReadOnly())throw new IOException("Cannot protect UI module");
                    byte[] buf=new byte[4096];int count;long total=0;
                    while((count=in.read(buf))!=-1){total+=count;if(total>1024*1024)throw new IOException("UI module too large");out.write(buf,0,count);}
                    if(total<52)throw new IOException("UI module incomplete");
                    out.getFD().sync();
                }
                uiPath=uiFile.getAbsolutePath();
            }else uiPath=null;
            if(uiRequested){
                try{modFiles=LegacyMods.stage(host,staging);modLoad=guestLoad;}
                catch(IOException e){session.record("MOD_STAGE_FAILED",e.toString(),false);}
            }
            List<File> result = new ArrayList<>(dexFiles);
            result.set(at,patched);
            pending = () -> {
                guestLoad.accept(path);
                session.record("LOAD_RETURNED", "Guest loader returned; awaiting native evidence", false);
                new Thread(()->{
                    boolean verified=false;
                    try { verified=LegacyReport.verifyNative(nativeLog.get(),path); }
                    catch (RuntimeException | LinkageError e) { Log.w(TAG,"Native log unavailable",e); }
                    session.record(verified ? "GUEST_CODE_CONFIRMED" : "LOAD_RETURNED_UNVERIFIED",
                        verified ? "Armbat reported JNI_OnLoad=0x00010006 for this session's ARMv7 smoke module"
                                 : "Loader returned, but exact JNI_OnLoad evidence was not available",!verified || uiPath==null);
                    if(verified && uiPath!=null) { uiAction=()->guestLoad.accept(uiPath); uiReady=true; }
                },"mucho-native-evidence").start();
            };
            session.record("PROBE_PREPARED","Read-only staged DEX; waiting for render callback",false);
            Log.i(TAG,"PROBE_PREPARED: GD 1.81 ARMv7, original APK unchanged");
            return result;
        } catch (Exception | LinkageError e) {
            pending = null;
            if (patched != null) patched.delete();
            if (module != null) module.delete();
            Log.w(TAG,"PROBE_SKIPPED: using original guest dex",e);
            session.record("PROBE_SKIPPED",e.getClass().getSimpleName()+": "+e.getMessage(),true);
            return dexFiles;
        }
    }

    private static void tickUi(){
        if(!uiReady)return;
        LegacyReport session=report;
        try{
            if(uiTick==null){
                uiReady=false;
                session.record("UI_LOAD_BEGIN","Loading ARMv7 Cocos2d UI module",false);
                Runnable load=uiAction;uiAction=null;
                if(load==null||guestLoader==null)throw new IllegalStateException("Guest bridge unavailable");
                load.run();
                Class<?> bridge=Class.forName("space.muchogdps.legacy.GuestUi",false,guestLoader);
                if(bridge.getClassLoader()!=guestLoader)throw new IllegalStateException("Wrong UI bridge loader");
                uiTick=bridge.getMethod("tick");
                uiReady=true;
                session.record("UI_BRIDGE_READY","Native tick bound; looking for main menu",false);
                if(!modFiles.isEmpty()){
                    try{
                        java.lang.reflect.Method register=bridge.getMethod("registerMod",String.class);
                        modTick=bridge.getMethod("tickMods");
                        songService=new LegacySongService(bridge,songEndpoint);
                        for(File module:modFiles){
                            session.record("MOD_LOAD_BEGIN",module.getName(),false);
                            try{modLoad.accept(module.getAbsolutePath());
                                int rc=((Integer)register.invoke(null,module.getAbsolutePath())).intValue();
                                session.record(rc==0?"MOD_LOADED":"MOD_INIT_FAILED",module.getName()+" status "+rc,false);
                            }catch(Exception|LinkageError e){session.record("MOD_LOAD_FAILED",module.getName()+": "+e,false);}
                        }
                    }catch(Exception|LinkageError e){modTick=null;session.record("MOD_BRIDGE_FAILED",e.toString(),false);}
                }
            }
            ++uiFrames;
            if(modTick!=null){try{int errors=((Integer)modTick.invoke(null)).intValue();if(errors!=0)session.record("MOD_TICK_FAILED","Disabled failed plugin mask "+errors,false);}catch(Exception|LinkageError e){modTick=null;session.record("MOD_TICK_FAILED",e.toString(),false);}}
            if(songService!=null&&uiFrames%6==0){
                try{songService.tick();}
                catch(Exception|LinkageError e){songService.close();songService=null;session.record("SONG_SERVICE_FAILED",e.getClass().getSimpleName(),false);}
            }
            int state=((Integer)uiTick.invoke(null)).intValue();
            if(state==1){uiAttached=true;session.record("NATIVE_MENU_ATTACHED","Cocos2d button added to MenuLayer",true);}
            else if(state==2)session.record("NATIVE_PANEL_OPENED","MuchoSDK panel opened",true);
            else if(state==3)session.record("NATIVE_PANEL_CLOSED","MuchoSDK panel closed",true);
            else if(state==4)session.record("NATIVE_PANEL_PAGE_CHANGED","Studio tab changed",false);
            else if(state<0){uiReady=false;session.record("NATIVE_UI_FAILED",LegacyUiStatus.describe(state),true);}
            else if(!uiAttached && uiFrames==900)session.record("UI_WAITING_FOR_MENU","No exact MenuLayer found; still checking",true);
        }catch(Exception|LinkageError e){
            uiReady=false;
            session.record("NATIVE_UI_FAILED",e.getClass().getSimpleName()+": "+e.getMessage(),true);
        }
    }

    /** Called from the guest's GL thread after nativeRender returns. */
    public static void safeTick() {
        Runnable action = pending;
        if (action == null) { tickUi(); return; }
        int frame = frames.incrementAndGet();
        LegacyReport session = report;
        if (frame == 1) {
            Log.i(TAG,"FIRST_GUEST_FRAME");
            if(session!=null)session.record("FIRST_GUEST_FRAME","Renderer returned; waiting for frame 60",false);
        }
        if (frame != 60) return;
        pending = null;
        try {
            Log.i(TAG,"GUEST_SMOKE_LOAD_BEGIN");
            if(session!=null)session.record("GUEST_SMOKE_LOAD_BEGIN","Frame 60; invoking guest linker",false);
            action.run();
            Log.i(TAG,"GUEST_SMOKE_LOAD_RETURNED; verify Armbat JNI_OnLoad result");
        } catch (Exception | LinkageError e) {
            Log.e(TAG,"GUEST_SMOKE_LOAD_FAILED",e);
            if(session!=null)session.record("GUEST_SMOKE_LOAD_FAILED",e.getClass().getSimpleName()+": "+e.getMessage(),true);
        }
    }
}
