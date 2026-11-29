package space.muchogdps.modern;
import android.app.Activity;
import android.content.res.loader.ResourcesLoader;
import android.content.res.loader.ResourcesProvider;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import java.io.*;
import java.lang.reflect.Method;
public final class ModernBridge {
    private static ResourcesLoader loader;
    private static ResourcesProvider provider;
    private static boolean nativeReady,disabled,first;
    private static native void nativeTick(String fingerprint,String report,String mods);
    private static void log(String text){
        Log.i("MuchoSDK.Modern",text);
        String path=System.getProperty("mucho.modern.report");
        if(path!=null)try(FileOutputStream o=new FileOutputStream(path,true)){o.write((text+"\n").getBytes("UTF-8"));}catch(IOException ignored){}
    }
    public static void mount(Activity activity){
        try{
            if(loader!=null)return;
            try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(new File(System.getProperty("mucho.modern.apk")),ParcelFileDescriptor.MODE_READ_ONLY)){
                provider=ResourcesProvider.loadFromApk(fd);
            }
            loader=new ResourcesLoader();loader.addProvider(provider);activity.getResources().addLoaders(loader);
            try(InputStream in=activity.getAssets().open("bigFont.fnt")){if(in.read()<0)throw new IOException("Empty game font");}
            log("GAME_ASSETS_READY");
        }catch(Exception e){log("GAME_ASSETS_FAILED: "+e);throw new IllegalStateException("Resource mount failed",e);}
    }
    public static void setApkPath(String ignored){
        try{
            Class<?> c=Class.forName("org.cocos2dx.lib.Cocos2dxHelper");
            Method m=c.getDeclaredMethod("nativeSetApkPath",String.class);m.setAccessible(true);
            m.invoke(null,System.getProperty("mucho.modern.apk"));log("GAME_APK_PATH_READY");
        }catch(Exception e){throw new IllegalStateException("Game APK path redirect failed",e);}
    }
    public static void tick(){
        if(disabled)return;
        try{
            if(!first){log("FIRST_GAME_FRAME");first=true;}
            if(!nativeReady){System.loadLibrary("mucho_modern");nativeReady=true;}
            nativeTick(System.getProperty("mucho.modern.engine"),System.getProperty("mucho.modern.report"),System.getProperty("mucho.modern.mods"));
        }catch(LinkageError | RuntimeException e){disabled=true;log("MENU_BRIDGE_FAILED: "+e);}
    }
}
