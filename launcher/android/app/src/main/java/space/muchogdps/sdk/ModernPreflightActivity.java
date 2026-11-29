package space.muchogdps.sdk;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.content.res.Resources;
import android.content.res.loader.ResourcesLoader;
import android.content.res.loader.ResourcesProvider;
import android.os.*;
import android.system.Os;
import android.system.OsConstants;
import android.widget.*;
import android.graphics.Color;
import android.graphics.Typeface;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** Read-only modern host preflight. Never executes game code or changes the source APK. */
public final class ModernPreflightActivity extends Activity {
    private TextView output;
    private Button share;
    private String result="Test running";
    private static final Set<String> exportsWanted=new TreeSet<>(Arrays.asList(
        "Java_org_cocos2dx_lib_Cocos2dxRenderer_nativeInit",
        "Java_org_cocos2dx_lib_Cocos2dxRenderer_nativeRender",
        "Java_org_cocos2dx_lib_Cocos2dxHelper_nativeSetApkPath",
        "_ZN7cocos2d10CCDirector14sharedDirectorEv"));
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(24,32,24,24);layout.setBackgroundColor(0xff10131a);
        layout.setOnApplyWindowInsetsListener((v,insets)->{v.setPadding(24,32+insets.getSystemWindowInsetTop(),24,24+insets.getSystemWindowInsetBottom());return insets;});
        TextView title=new TextView(this);title.setText("MuchoSDK • Modern host preflight");title.setTextColor(0xffa89bff);title.setTextSize(22);layout.addView(title);
        share=new Button(this);share.setText("Share report");share.setEnabled(false);layout.addView(share);
        share.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,result);startActivity(Intent.createChooser(i,"Share diagnostics"));});
        output=new TextView(this);output.setTextColor(0xffe7ebf5);output.setTypeface(Typeface.MONOSPACE);output.setTextIsSelectable(true);output.setText("Inspecting installed game…");
        ScrollView scroll=new ScrollView(this);scroll.addView(output);layout.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Button back=new Button(this);back.setText("Back");back.setOnClickListener(v->finish());layout.addView(back);setContentView(layout);
        final String pkg=getIntent().getStringExtra("gamePackage");
        new Thread(()->{
            StringBuilder log=new StringBuilder("MuchoSDK 0.4.2 / modern preflight\n");
            try{inspect(pkg,log);}catch(Exception | LinkageError e){log.append("\nERROR: ").append(e);}
            log.append("\n\nGAME HOST: NOT STARTED\nGame engine was not executed. No game files changed.");
            String done=log.toString();
            runOnUiThread(()->{if(!isDestroyed()){result=done;output.setText(done);share.setEnabled(true);}});
        },"modern-inspection").start();
    }
    private void inspect(String pkg,StringBuilder log)throws Exception{
        log.append("Android API: ").append(Build.VERSION.SDK_INT).append("\nABIs: ").append(Arrays.toString(Build.SUPPORTED_ABIS))
            .append("\nProcess: ").append(android.os.Process.is64Bit()?"64-bit":"32-bit")
            .append("\nPage size: ").append(Os.sysconf(OsConstants._SC_PAGESIZE)).append("\n").append(NativeBridge.status()).append("\n");
        if(Build.VERSION.SDK_INT<30)throw new IOException("Modern resources API requires Android 11 or newer");
        if(pkg==null)throw new IOException("No game selected");
        PackageInfo p=getPackageManager().getPackageInfo(pkg,0);ApplicationInfo app=p.applicationInfo;
        if(app==null)throw new IOException("Missing application info");
        log.append("\nPackage: ").append(pkg).append("\nVersion: ").append(p.versionName).append(" / ").append(p.versionCode)
            .append("\nGame target SDK: ").append(app.targetSdkVersion).append("\n");
        List<String> apks=new ArrayList<>();apks.add(app.sourceDir);
        if(app.splitSourceDirs!=null)Collections.addAll(apks,app.splitSourceDirs);
        log.append("APK count (base + splits): ").append(apks.size()).append("\n");
        boolean arm64=false,engine=false;
        for(String file:apks){
            try(ZipFile zip=new ZipFile(file)){
                Set<String> abis=new TreeSet<>();
                Enumeration<? extends ZipEntry> en=zip.entries();
                while(en.hasMoreElements()){
                    ZipEntry entry=en.nextElement();String[] parts=entry.getName().split("/");
                    if(parts.length!=3||!parts[0].equals("lib")||!parts[2].endsWith(".so"))continue;
                    abis.add(parts[1]);
                    if(!parts[1].equals("arm64-v8a"))continue;
                    arm64=true;
                    if(!parts[2].equals("libcocos2dcpp.so")&&!parts[2].equals("libcocos2d.so"))continue;
                    engine=true;
                    File tmp=File.createTempFile("modern-engine-",".so",getCacheDir());
                    try{
                        try(InputStream in=zip.getInputStream(entry);OutputStream out=new FileOutputStream(tmp)){LocalTestApk.transfer(in,out,256L*1024*1024);}
                        try(RandomAccessFile f=new RandomAccessFile(tmp,"r")){
                            if(f.length()<64||f.readInt()!=0x7f454c46||f.readUnsignedByte()!=2||f.readUnsignedByte()!=1)throw new IOException("Not a little-endian ELF64 engine");
                            f.seek(18);if(f.readUnsignedByte()!=183||f.readUnsignedByte()!=0)throw new IOException("Not AArch64");
                        }
                        log.append("\nARM64 engine: ").append(parts[2]).append("\nSHA256: ").append(hash(tmp)).append("\n");
                        Set<String> found=ElfInspector.exported(tmp,exportsWanted,false);
                        for(String s:exportsWanted)log.append(found.contains(s)?" + ":" - ").append(s).append("\n");
                    }finally{tmp.delete();}
                }
                log.append(new File(file).getName()).append(" ABIs: ").append(abis).append("\n");
            }
        }
        log.append("\nARM64 libraries: ").append(arm64?"FOUND":"MISSING")
            .append("\nARM64 Cocos2d: ").append(engine?"FOUND":"MISSING").append("\n");
        // A resource loader on a fresh configuration context, not global asset-manager mutation.
        Context isolated=createConfigurationContext(getResources().getConfiguration());
        Resources resources=isolated.getResources();
        ResourcesLoader loader=new ResourcesLoader();
        List<ResourcesProvider> providers=new ArrayList<>();
        try{
            for(String apk:apks){
                try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(new File(apk),ParcelFileDescriptor.MODE_READ_ONLY)){
                    ResourcesProvider provider=ResourcesProvider.loadFromApk(fd);
                    providers.add(provider);loader.addProvider(provider);
                }
            }
            resources.addLoaders(loader);
            log.append("\nResourcesLoader: MOUNTED ").append(providers.size()).append(" APK(s)\n");
            // Inspect assets through the mounted resources; no game lifecycle is called.
            try(InputStream font=resources.getAssets().open("bigFont.fnt")){
                log.append("Game font: ").append(font.read()>=0?"READABLE":"EMPTY").append("\n");
            }catch(IOException ex){log.append("Game font: not present at standard path\n");}
        }catch(Exception | LinkageError e){log.append("\nResourcesLoader error: ").append(e).append("\n");}
        finally{
            try{resources.removeLoaders(loader);}catch(RuntimeException ignored){}
            try{loader.clearProviders();}catch(RuntimeException ignored){}
            for(ResourcesProvider provider:providers)try{provider.close();}catch(Exception ignored){}
        }
    }
    private static String hash(File file)throws Exception{
        MessageDigest d=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(file)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)d.update(b,0,n);}
        StringBuilder s=new StringBuilder();for(byte b:d.digest())s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();
    }
}
