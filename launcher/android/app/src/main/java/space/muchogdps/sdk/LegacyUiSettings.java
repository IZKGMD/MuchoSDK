package space.muchogdps.sdk;
import android.content.Context;
import java.io.*;
/** Private cross-process opt-out; takes effect on next guest launch. */
final class LegacyUiSettings {
    private static File marker(Context c){return new File(c.getFilesDir(),"legacy-ui-disabled");}
    static boolean enabled(Context c){return !marker(c).exists();}
    static void setEnabled(Context c,boolean value)throws IOException{
        File f=marker(c);
        if(value){if(f.exists()&&!f.delete())throw new IOException("Cannot enable UI");}
        else if(!f.exists()&&!f.createNewFile())throw new IOException("Cannot disable UI");
    }
}
