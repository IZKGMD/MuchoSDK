package space.muchogdps.sdk;
final class NativeBridge {
    private static boolean loaded;
    static {
        try { System.loadLibrary("mucho_cocos"); loaded=true; }
        catch(LinkageError | SecurityException e) { loaded=false; }
    }
    private static native int[] probeNative();
    static String status() {
        if(!loaded) return "Native library unavailable for this device";
        try {
            int[] r=probeNative();
            if(r==null || r.length!=3) return "Native probe failed";
            return "Native SDK loaded • ABI "+r[0]+"\nCocos2d in launcher process: "+(r[1]==1?"present":"not loaded")+"\nExports in this process: "+Integer.bitCount(r[2])+"/7\nGame process is separate; in-game integration unavailable.";
        } catch(LinkageError | RuntimeException e) { return "Native probe error: "+e.getMessage(); }
    }
}
