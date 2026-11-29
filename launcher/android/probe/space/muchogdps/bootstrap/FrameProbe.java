package space.muchogdps.bootstrap;
public final class FrameProbe {
    private static boolean loaded, disabled;
    private static native void tick();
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
