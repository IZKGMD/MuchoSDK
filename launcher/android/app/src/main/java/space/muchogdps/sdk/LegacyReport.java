package space.muchogdps.sdk;

import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

/** Latest diagnostic lives in app-private files shared by launcher and :arm32.
 * Readers see a complete snapshot; no storage permission is needed for it. */
final class LegacyReport {
    private static final String TAG="MuchoSDK.Legacy";
    private static final String NAME="legacy-arm32-report.txt";
    private static final int MAX=64*1024;
    private final Context context;
    private final String session=UUID.randomUUID().toString();
    private final StringBuilder events=new StringBuilder();
    private boolean exported;
    LegacyReport(Context context) { this.context=context.getApplicationContext(); }
    private static String now() {
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX",Locale.ROOT).format(new Date());
    }
    synchronized void record(String state,String detail,boolean terminal) {
        events.append(now()).append(" ").append(state).append(" ")
              .append(LegacyReportFormat.singleLine(detail)).append('\n');
        String snapshot="Status: "+state+"\nMuchoSDK 0.10.1 Legacy diagnostics\nSession: "+session+
            "\nAndroid API: "+Build.VERSION.SDK_INT+"\nHost ABIs: "+Arrays.toString(Build.SUPPORTED_ABIS)+
            "\nPID: "+android.os.Process.myPid()+"\n\n"+events;
        File target=new File(context.getFilesDir(),NAME);
        File temp=new File(context.getFilesDir(),NAME+"."+session+".tmp");
        try {
            try(FileOutputStream out=new FileOutputStream(temp)) {
                out.write(snapshot.getBytes(StandardCharsets.UTF_8));out.getFD().sync();
            }
            if(!temp.renameTo(target)) throw new IOException("Cannot publish report");
        } catch (IOException | RuntimeException e) {
            Log.w(TAG,"Private report write failed",e);temp.delete();
        }
        if(terminal && !exported) {
            exported=true;
            new Thread(()->{
                try { export(context,snapshot); }
                catch (IOException | RuntimeException e) { Log.w(TAG,"Automatic report export failed; use launcher Export logs",e); }
            },"mucho-report-export").start();
        }
    }
    static String read(Context c) {
        try { return tail(new File(c.getFilesDir(),NAME),MAX); }
        catch(IOException | RuntimeException e) { return "No legacy report yet. Launch a game from the integrated Legacy library."; }
    }
    static String tail(File file,int bytes) throws IOException {
        try(RandomAccessFile in=new RandomAccessFile(file,"r")){
            long size=in.length();int length=(int)Math.min(size,bytes);
            in.seek(size-length);byte[] data=new byte[length];in.readFully(data);
            return new String(data,StandardCharsets.UTF_8);
        }
    }
    /** Inspect just the native marker, not the rest of the potentially private runtime log. */
    static boolean verifyNative(String logPath,String modulePath) {
        if(logPath==null||logPath.isEmpty())return false;
        try { return LegacyReportFormat.hasSmokeProof(tail(new File(logPath),256*1024),modulePath); }
        catch(IOException | RuntimeException e) { return false; }
    }
    static String export(Context c,String snapshot) throws IOException {
        if(Build.VERSION.SDK_INT<29)throw new IOException("Downloads export requires Android 10+");
        if("NO_REPORT".equals(LegacyReportFormat.status(snapshot)))throw new IOException("Launch a legacy game first");
        String name="MuchoSDK-legacy-"+new SimpleDateFormat("yyyyMMdd-HHmmss-SSS",Locale.ROOT).format(new Date())+
            "-"+UUID.randomUUID().toString().substring(0,8)+".txt";
        ContentResolver resolver=c.getContentResolver();
        ContentValues values=new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME,name);
        values.put(MediaStore.Downloads.MIME_TYPE,"text/plain");
        values.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/MuchoSDK");
        values.put(MediaStore.Downloads.IS_PENDING,1);
        Uri uri=resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
        if(uri==null)throw new IOException("Cannot create Downloads entry");
        try {
            try(OutputStream out=resolver.openOutputStream(uri,"w")){
                if(out==null)throw new IOException("Cannot open Downloads entry");
                out.write(snapshot.getBytes(StandardCharsets.UTF_8));
            }
            ContentValues ready=new ContentValues();ready.put(MediaStore.Downloads.IS_PENDING,0);
            if(resolver.update(uri,ready,null,null)!=1)throw new IOException("Cannot publish Downloads entry");
            return "Download/MuchoSDK/"+name;
        } catch(IOException | RuntimeException e) {
            try { resolver.delete(uri,null,null); } catch(RuntimeException ignored) {}
            throw e;
        }
    }
}
