package space.muchogdps.bootstrap;
public final class FrameProbe {
    private static boolean loaded, disabled;
    private static native void tick();
    public static void setApkPath(String original){
        String source=System.getProperty("muchosdk.host.source",original);
        try{
            Class<?> c=Class.forName("org.cocos2dx.lib.Cocos2dxHelper");
            java.lang.reflect.Method m=c.getDeclaredMethod("nativeSetApkPath",String.class);
            m.setAccessible(true);m.invoke(null,source);
            android.util.Log.i("MuchoSDK.Game","HOST_APK_PATH_READY");
        }catch(Exception ex){throw new IllegalStateException("Cannot initialize game asset path",ex);}
    }
    public static void safeTick(){
        if(disabled)return;
        try{
            if(!loaded){System.loadLibrary("mucho_cocos");loaded=true;}
            tick();
        }catch(LinkageError e){
            disabled=true;
            android.util.Log.e("MuchoSDK.Game","Frame probe unavailable",e);
        }
    }
}
