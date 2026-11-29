package space.muchogdps.bootstrap;
public final class FrameProbe {
    private static boolean loaded, disabled;
    private static final String MOD_DIRECTORY = System.getProperty("muchosdk.host.mods");
    private static final String ENGINE_SHA256 = System.getProperty("muchosdk.host.engine.sha256");
    private static final int GAME_VERSION_CODE = Integer.getInteger("muchosdk.host.game.versionCode", 0);
    private static native void tick();
    private static native void tickHosted(String modDirectory, String engineFingerprint, int versionCode);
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
            if (MOD_DIRECTORY == null) tick();
            else tickHosted(MOD_DIRECTORY, ENGINE_SHA256, GAME_VERSION_CODE);
        }catch(LinkageError e){
            disabled=true;
            android.util.Log.e("MuchoSDK.Game","Frame probe unavailable",e);
        }
    }
}
