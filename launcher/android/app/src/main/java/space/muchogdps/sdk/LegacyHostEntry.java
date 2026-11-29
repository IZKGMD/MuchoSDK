package space.muchogdps.sdk;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.AssetManager;
import android.os.*;
import android.util.Log;
import android.widget.TextView;
import dalvik.system.DexClassLoader;
import java.io.*;
import java.lang.reflect.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** Experimental, fail-closed host for the locally inspected GD 1.81 x86 build.
 * No installed APK is changed. A private DEX cache and private native copies
 * are made on launch. This is deliberately restricted to Android 7-era APIs.
 */
public final class LegacyHostEntry extends Activity {
    static final String TAG="MuchoSDK.Host";

    static DexClassLoader gameLoader;
    static String sourceApk;
    static String gameClass;
    private TextView status;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        status=new TextView(this);status.setTextSize(20);status.setPadding(24,24,24,24);
        status.setText("MuchoSDK: preparing hosted GD 1.81…");setContentView(status);
        final String pkg=getIntent().getStringExtra("gamePackage");
        if(gameLoader!=null){fail("Host process already used. Close the previous session before retrying.",null);return;}
        new Thread(()->{
            try{
                prepare(pkg);
                runOnUiThread(()->{
                    try{
                        if(isFinishing())return;
                        installInstrumentation();
                        startActivity(new Intent(this,HostedGameActivity.class));
                        finish();
                    }catch(Exception | LinkageError e){fail("Cannot start hosted activity",e);}
                });
            }catch(Exception | LinkageError e){runOnUiThread(()->fail("Host preparation failed",e));}
        },"mucho-prepare").start();
    }
    private void fail(String message,Throwable cause){
        String text=message+(cause==null?"":"\n"+cause);
        Log.e(TAG,text,cause);status.setText(text);
    }
    private void prepare(String pkg)throws Exception{
        if(Build.VERSION.SDK_INT<23||Build.VERSION.SDK_INT>27)throw new IOException("Experimental legacy host requires Android API 23–27");
        if(android.os.Process.is64Bit()||!Arrays.asList(Build.SUPPORTED_ABIS).contains("x86"))throw new IOException("Requires an x86 32-bit process");
        if(pkg==null)throw new IOException("No game selected");
        PackageInfo p=getPackageManager().getPackageInfo(pkg,0);
        String activityClass=LegacyCompatibility.activityClass(pkg,p.versionName,p.versionCode);
        if(p.applicationInfo==null||activityClass==null)throw new IOException("Expected GD 1.81 (20) or GD Lite 1.81 (21)");
        String apk=p.applicationInfo.sourceDir;
        File directory=new File(getCodeCacheDir(),"legacy-host-"+UUID.randomUUID());
        File libs=new File(directory,"lib"), optimized=new File(directory,"opt");
        if((!libs.isDirectory()&&!libs.mkdirs())||(!optimized.isDirectory()&&!optimized.mkdirs()))throw new IOException("Cannot create private game cache");
        File runtimeDex=new File(directory,"game.dex");
        String fingerprint;
        try(ZipFile z=new ZipFile(apk)){
            ZipEntry engine=z.getEntry("lib/x86/libcocos2dcpp.so");
            if(engine==null)throw new IOException("No x86 Cocos2d engine");
            File engineFile=new File(libs,"libcocos2dcpp.so");
            copy(z.getInputStream(engine),engineFile,128L*1024*1024);
            fingerprint=hash(engineFile);
            Log.i(TAG,"ENGINE_SHA256: "+fingerprint);
            Set<String> exports=ElfInspector.exported(engineFile,LegacyCompatibility.REQUIRED,true);
            Set<String> missing=LegacyCompatibility.missing(exports);
            if(!missing.isEmpty())throw new IOException("Missing legacy JNI exports: "+missing+"\nSHA-256: "+fingerprint);
            boolean known=LegacyCompatibility.isKnown(fingerprint);
            if(!known&&!getIntent().getBooleanExtra("allowExperimental",false))
                throw new IOException("Unknown engine build; explicit experimental launch required. SHA-256: "+fingerprint);
            Log.i(TAG,"ENGINE_PREFLIGHT: "+(known?"known inspected fingerprint":"unknown fingerprint; JNI preflight passed, ABI unverified")+" exports="+exports.size());
            if(z.getEntry("classes.dex")==null||z.getEntry("classes2.dex")!=null)throw new IOException("Expected a single-dex game");
            // The selected, user-authorized game's own x86 libraries are loaded in our private host only.
            Enumeration<? extends ZipEntry> it=z.entries();
            while(it.hasMoreElements()){
                ZipEntry e=it.nextElement();
                String name=e.getName();
                if(!name.matches("lib/x86/lib[A-Za-z0-9_.+-]+\\.so"))continue;
                String basename=name.substring("lib/x86/".length());
                if(basename.equals("libmucho_cocos.so"))throw new IOException("Unexpected pre-existing SDK library");
                if(!basename.equals("libcocos2dcpp.so"))copy(z.getInputStream(e),new File(libs,basename),128L*1024*1024);
            }
            copy(getAssets().open("probe-libs/x86/libmucho_cocos.so"),new File(libs,"libmucho_cocos.so"),10L*1024*1024);
            byte[] dex;
            try(InputStream in=z.getInputStream(z.getEntry("classes.dex"));InputStream helper=getAssets().open("frame-probe.dex")){dex=DexPatch.patch(in,helper,true);}
            if(runtimeDex.exists()&&!runtimeDex.setWritable(true))throw new IOException("Cannot refresh runtime cache");
            try(OutputStream out=new FileOutputStream(runtimeDex)){out.write(dex);}
            runtimeDex.setReadOnly();
        }
        sourceApk=apk;
        System.setProperty("muchosdk.host.source",apk);
        System.setProperty("muchosdk.host.mods", LegacyMods.directory(this).getAbsolutePath());
        System.setProperty("muchosdk.host.engine.sha256", fingerprint);
        System.setProperty("muchosdk.host.game.versionCode", Integer.toString(p.versionCode));
        DexClassLoader loader=new DexClassLoader(runtimeDex.getAbsolutePath(),optimized.getAbsolutePath(),libs.getAbsolutePath(),getClassLoader());
        Class<?> game=Class.forName(activityClass,false,loader);
        if(!Activity.class.isAssignableFrom(game))throw new IOException("Game activity incompatible");
        gameClass=activityClass;
        gameLoader=loader;
        Log.i(TAG,"HOST_PREPARED: "+pkg+" version 1.81; original APK unchanged");
    }
    private static void copy(InputStream source,File destination,long limit)throws IOException{
        try(InputStream in=source;OutputStream out=new FileOutputStream(destination)){
            LocalTestApk.transfer(in,out,limit);
        }
    }
    private static String hash(File path)throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(path)){
            byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1)digest.update(buffer,0,n);
        }
        StringBuilder b=new StringBuilder();for(byte v:digest.digest())b.append(String.format(Locale.ROOT,"%02x",v&255));return b.toString();
    }
    private static void installInstrumentation()throws Exception{
        Class<?> thread=Class.forName("android.app.ActivityThread");
        Method current=thread.getDeclaredMethod("currentActivityThread");current.setAccessible(true);
        Object activityThread=current.invoke(null);
        Field field=thread.getDeclaredField("mInstrumentation");field.setAccessible(true);
        Instrumentation original=(Instrumentation)field.get(activityThread);
        field.set(activityThread,new HostInstrumentation(original));
    }
    private static final class HostInstrumentation extends Instrumentation{
        private final Instrumentation original;
        HostInstrumentation(Instrumentation original){this.original=original;}
        @Override public Activity newActivity(ClassLoader loader,String name,Intent intent)throws InstantiationException,IllegalAccessException,ClassNotFoundException{
            if(!HostedGameActivity.class.getName().equals(name))return original.newActivity(loader,name,intent);
            try{
                Activity game=original.newActivity(gameLoader,gameClass,intent);
                Log.i(TAG,"HOST_ACTIVITY_CREATED: "+game.getClass().getName()+" pid="+android.os.Process.myPid());
                return game;
            }catch(Exception | LinkageError e){
                Log.e(TAG,"HOST_ACTIVITY_FAILED",e);
                intent.putExtra("hostError",e.toString());
                return original.newActivity(loader,name,intent);
            }
        }
        @Override public void callActivityOnCreate(Activity activity,Bundle state){
            if(!gameClass.equals(activity.getClass().getName())){original.callActivityOnCreate(activity,state);return;}
            try{
                AssetManager assets=activity.getAssets();
                Method add=AssetManager.class.getMethod("addAssetPath",String.class);
                int cookie=(Integer)add.invoke(assets,sourceApk);
                if(cookie==0)throw new IOException("Could not mount game assets");
                try(InputStream check=assets.open("bigFont.fnt")){if(check.read()<0)throw new IOException("Game font asset empty");}
                Log.i(TAG,"HOST_ASSETS_READY");
                original.callActivityOnCreate(activity,state);
                Log.i(TAG,"HOST_ONCREATE_COMPLETE");
            }catch(Exception | LinkageError e){
                Log.e(TAG,"HOST_ONCREATE_FAILED",e);
                activity.finish();
            }
        }
    }
}
