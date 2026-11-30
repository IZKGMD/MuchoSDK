package space.muchogdps.sdk;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import java.util.Arrays;

/** Public upstream import protocol, not a claim of guest execution. */
final class ArmbatBridge {
    static final String PACKAGE="dev.armbat";
    static final String RELEASE="https://github.com/dima-xd/armbat/releases/tag/v0.1.5";
    static final String APK_TYPE="application/vnd.android.package-archive";
    static boolean supported(){return Build.VERSION.SDK_INT>=31&&Arrays.asList(Build.SUPPORTED_64_BIT_ABIS).contains("arm64-v8a");}
    static Intent launcher(Activity a){return a.getPackageManager().getLaunchIntentForPackage(PACKAGE);}
    static void open(Activity a){Intent i=launcher(a);if(i==null)throw new ActivityNotFoundException("Armbat is not installed");a.startActivity(i);}
    static void importArchive(Activity a,Uri uri){
        if(!supported())throw new IllegalStateException("Requires Android 12+ ARM64");
        if(uri==null||!"content".equals(uri.getScheme()))throw new IllegalArgumentException("Choose an APK using the document picker");
        Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,APK_TYPE)
            .setClassName(PACKAGE,"dev.armbat.MainActivity").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("Selected game APK",uri));
        a.startActivity(i);
    }
}
