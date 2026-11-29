package space.muchogdps.sdk;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.util.Log;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class LaunchDebug {
    private final Context context;
    private final SharedPreferences prefs;
    private static final int MAX=32000;
    LaunchDebug(Context c){context=c.getApplicationContext();prefs=context.getSharedPreferences("launch_debug",Context.MODE_PRIVATE);}
    synchronized void log(String stage,String message){
        String entry=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).format(new Date())+" ["+stage+"] "+message+"\n";
        Log.i("MuchoSDK",entry.length()>3000?entry.substring(0,3000):entry);
        String next=prefs.getString("log","")+entry;
        if(next.length()>MAX)next=next.substring(next.length()-MAX);
        prefs.edit().putString("log",next).apply();
    }
    synchronized void clear(){prefs.edit().remove("log").apply();}
    String describe(String pkg){
        try{
            PackageInfo info=context.getPackageManager().getPackageInfo(pkg,0);
            return "package="+pkg+" | version="+info.versionName+" | versionCode="+info.versionCode;
        }catch(Exception ex){return "package="+pkg+" | metadata unavailable";}
    }
    synchronized String report(){
        return "MuchoSDK 0.3.1 / DEBUG\nAndroid API "+Build.VERSION.SDK_INT+
            "\nSupported ABIs: "+android.text.TextUtils.join(", ",Build.SUPPORTED_ABIS)+
            "\nLauncher process: "+android.os.Process.myPid()+
            "\n"+NativeBridge.status()+"\n\n"+prefs.getString("log","No events recorded.");
    }
}
