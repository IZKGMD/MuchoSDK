package space.muchogdps.sdk;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.*;
import android.util.Log;
import android.widget.*;
import dalvik.system.DexClassLoader;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

public final class ModernHostEntry extends Activity {
    static volatile DexClassLoader gameLoader;
    static volatile File report;
    private TextView status;
    private static final String ENGINE="46b0e17f6323979f5cd415a8a241269ac384f796a5ef35e668dfe7af3346d0c1";
    private static final String FMOD="69e6e1a89ab863ddaf75cb6ba7705eed510da019d4ce6d3e3cbc61adc640c2eb";
    private static final String DEX="a4a10cfaa3b1633cc596834360055515b1db969d19fc3a8118dab5abd1b61446";
    static synchronized void record(String s){
        Log.i("MuchoSDK.Modern",s);
        if(report!=null)try(FileOutputStream o=new FileOutputStream(report,true)){o.write((s+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));}catch(IOException ignored){}
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(32,32,32,32);
        status=new TextView(this);status.setText("Preparing independent MuchoSDK host...");status.setTextSize(18);l.addView(status);
        Button close=new Button(this);close.setText("Exit host session");close.setOnClickListener(v->{finishAndRemoveTask();android.os.Process.killProcess(android.os.Process.myPid());});l.addView(close);setContentView(l);
        if(gameLoader!=null){status.setText("Previous session is still loaded. Exit host session and relaunch.");return;}
        report=new File(getFilesDir(),"modern-session.txt");
        try(FileOutputStream f=new FileOutputStream(report)){f.write("MuchoSDK 0.6.6 standalone ARM64\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));}catch(IOException ignored){}
        Thread.UncaughtExceptionHandler old=Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
            record("UNCAUGHT: "+Log.getStackTraceString(error));
            if(old!=null)old.uncaughtException(thread,error);
        });
        String pkg=getIntent().getStringExtra("gamePackage");
        new Thread(()->{
            try{
                prepare(pkg);
                runOnUiThread(()->{
                    if(isFinishing())return;
                    record("HOST_PREPARED: starting game in same host process");
                    startActivity(new Intent(this,ModernGameActivity.class));finish();
                });
            }catch(Exception | LinkageError e){
                record("HOST_FAILED: "+Log.getStackTraceString(e));
                runOnUiThread(()->status.setText("Host failed:\n"+e));
            }
        },"mucho-modern-prepare").start();
    }
    private void prepare(String pkg)throws Exception{
        record("API="+Build.VERSION.SDK_INT+" ABIs="+Arrays.toString(Build.SUPPORTED_ABIS)+" process64="+android.os.Process.is64Bit());
        if(Build.VERSION.SDK_INT<30 || !android.os.Process.is64Bit() || !Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a"))
            throw new IOException("Requires Android 11+ ARM64 process");
        if(pkg==null)throw new IOException("No game selected");
        PackageInfo p=getPackageManager().getPackageInfo(pkg,0);
        if(p.applicationInfo==null||p.versionCode!=42||!"2.2.145".equals(p.versionName))
            throw new IOException("This adapter expects internal GD version 2.2.145 / versionCode 42");
        if(p.applicationInfo.splitSourceDirs!=null&&p.applicationInfo.splitSourceDirs.length>0)
            throw new IOException("Only the inspected single APK is supported by this preview");
        String source=p.applicationInfo.sourceDir;
        File dir=new File(getCodeCacheDir(),"modern-"+UUID.randomUUID());File libs=new File(dir,"lib");
        if(!libs.mkdirs())throw new IOException("Cannot create private host directory");
        try(ZipFile z=new ZipFile(source)){
            indexGJAssets(z);
            extract(z,"lib/arm64-v8a/libfmod.so",new File(libs,"libfmod.so"),FMOD);
            extract(z,"lib/arm64-v8a/libcocos2dcpp.so",new File(libs,"libcocos2dcpp.so"),ENGINE);
            ZipEntry dexEntry=z.getEntry("classes.dex");
            if(dexEntry==null||z.getEntry("classes2.dex")!=null)throw new IOException("Expected single DEX");
            byte[] raw;
            try(InputStream in=z.getInputStream(dexEntry);ByteArrayOutputStream out=new ByteArrayOutputStream()){
                LocalTestApk.transfer(in,out,16*1024*1024);raw=out.toByteArray();
            }
            if(!DEX.equals(hex(MessageDigest.getInstance("SHA-256").digest(raw))))throw new IOException("DEX fingerprint differs from inspected client");
            byte[] patched;
            try(InputStream helper=getAssets().open("modern-bridge.dex")){patched=ModernDexPatch.patch(new ByteArrayInputStream(raw),helper);}
            File runtime=new File(dir,"game.dex");
            // Android 14+: set read-only before writing using the already-open descriptor.
            try(FileOutputStream out=new FileOutputStream(runtime)){
                if(!runtime.setReadOnly())throw new IOException("Cannot mark DEX read-only");out.write(patched);
            }
            File sdk=new File(libs,"libmucho_modern.so");
            try(InputStream in=getAssets().open("modern-libs/arm64-v8a/libmucho_modern.so");FileOutputStream out=new FileOutputStream(sdk)){
                if(!sdk.setReadOnly())throw new IOException("Cannot mark SDK read-only");LocalTestApk.transfer(in,out,16*1024*1024);
            }
            System.setProperty("mucho.modern.apk",source);
            System.setProperty("mucho.modern.report",report.getAbsolutePath());
            System.setProperty("mucho.modern.engine",ENGINE);
            System.setProperty("mucho.modern.mods",ModernMods.directory(this).getAbsolutePath());
            DexClassLoader loader=new DexClassLoader(runtime.getAbsolutePath(),dir.getAbsolutePath(),libs.getAbsolutePath(),getClassLoader());
            Class<?> activity=Class.forName("com.robtopx.geometryjump.GeometryJump",false,loader);
            if(!Activity.class.isAssignableFrom(activity))throw new IOException("Game Activity is incompatible");
            gameLoader=loader;
        }
        record("DEX_PATCHED: mount + APK path + render callback");
    }
    private void indexGJAssets(ZipFile zip)throws IOException{
        // Index only names of stock textures, not their bytes. No game art
        // is copied into the SDK APK. Frame-atlas names are checked in C++.
        String[] wanted={"GJ_gradientBG.png","game_bg_01_001.png","square02b_001.png","square02_001.png","square01_001.png","GJ_square01.png","GJ_square02.png","GJ_square04.png","GJ_square07.png","square02b_small.png","square02c_001.png","GJ_button_01.png","GJ_button_02.png","GJ_button_04.png","GJ_button_05.png","GJ_closeBtn_001.png","GJ_checkOn_001.png","GJ_checkOff_001.png","GJ_plainBtn_001.png","GJ_arrow_03_001.png","GJ_downloadsIcon_001.png","GJ_infoIcon_001.png","GJ_optionsBtn_001.png","GJ_updateBtn_001.png","GJ_filterIcon_001.png","GJ_deleteIcon_001.png","GJ_sortIcon_001.png","GJ_importBtn_001.png","GJ_infoBtn_001.png"};
        int count=0;
        try(PrintWriter out=new PrintWriter(new File(getFilesDir(),"modern-gj-assets.txt"),"UTF-8")){
            for(String name:wanted){
                String stem=name.substring(0,name.length()-4);
                if(zip.getEntry("assets/"+name)!=null||zip.getEntry("assets/"+stem+"-hd.png")!=null||zip.getEntry("assets/"+stem+"-uhd.png")!=null){
                    out.println(name);count++;
                }
            }
            if(out.checkError())throw new IOException("Cannot write texture index");
        }
        record("GJ_TEXTURE_FILE_NAMES_INDEXED: "+count);
    }
    private static void extract(ZipFile z,String name,File out,String expected)throws Exception{
        ZipEntry e=z.getEntry(name);if(e==null)throw new IOException("Missing "+name);
        try(InputStream in=z.getInputStream(e);FileOutputStream dest=new FileOutputStream(out)){
            if(!out.setReadOnly())throw new IOException("Cannot mark native file read-only");
            LocalTestApk.transfer(in,dest,128L*1024*1024);
        }
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(out)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)digest.update(b,0,n);}
        String actual=hex(digest.digest());record(name+" SHA256="+actual);
        if(!expected.equals(actual))throw new IOException("Unsupported library fingerprint "+name);
    }
    private static String hex(byte[] bytes){StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
}
