package space.muchogdps.sdk;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.zip.ZipFile;
import org.json.*;

/** Read-only APK identification and launch of an already installed game. */
public final class MainActivity extends Activity {
    private TextView report;
    private Button pick;
    private static final int PICK = 1;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL);
        int padding=(int)(20*getResources().getDisplayMetrics().density); layout.setPadding(padding,padding,padding,padding);
        TextView title=new TextView(this); title.setText("MuchoSDK"); title.setTextSize(32); layout.addView(title);
        TextView sub=new TextView(this); sub.setText("One SDK. Every Version.\nDeveloper preview • inventory only"); layout.addView(sub);
        pick=new Button(this); pick.setText("Inspect game APK"); layout.addView(pick);
        pick.setOnClickListener(v->{ Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("*/*"); i.addCategory(Intent.CATEGORY_OPENABLE); startActivityForResult(i,PICK); });
        Button launch=new Button(this); launch.setText("Launch installed GD (unmodified)"); layout.addView(launch);
        launch.setOnClickListener(v->{ Intent i=getPackageManager().getLaunchIntentForPackage("com.robtopx.geometryjump"); if(i==null) Toast.makeText(this,"Geometry Dash is not installed",Toast.LENGTH_LONG).show(); else startActivity(i); });
        report=new TextView(this); report.setTextIsSelectable(true); report.setText("Select a legally obtained APK. No files are modified.");
        ScrollView scroll=new ScrollView(this); scroll.addView(report); layout.addView(scroll); setContentView(layout);
    }
    @Override protected void onActivityResult(int req,int result,Intent data) {
        super.onActivityResult(req,result,data);
        if(req!=PICK||result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData(); pick.setEnabled(false); report.setText("Inspecting…");
        new Thread(()->{ String message; File tmp=null;
            try {
                tmp=File.createTempFile("inspect-",".apk",getCacheDir()); MessageDigest digest=MessageDigest.getInstance("SHA-256");
                try(InputStream in=getContentResolver().openInputStream(uri); OutputStream out=new FileOutputStream(tmp)) {
                    if(in==null)throw new IOException("Cannot open file"); byte[] buf=new byte[65536]; int n; long count=0;
                    while((n=in.read(buf))!=-1){count+=n;if(count>1024L*1024*1024)throw new IOException("APK exceeds 1 GiB limit"); digest.update(buf,0,n);out.write(buf,0,n);}
                }
                StringBuilder h=new StringBuilder();for(byte b:digest.digest())h.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
                PackageInfo p=getPackageManager().getPackageArchiveInfo(tmp.getPath(),0);
                if(p==null)throw new IOException("Not a readable Android APK");
                if(!"com.robtopx.geometryjump".equals(p.packageName))throw new IOException("Not the expected Geometry Dash package");
                String profile="Unknown build";
                try(InputStream in=getAssets().open("catalog.json")){ ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
                    JSONArray a=new JSONObject(out.toString("UTF-8")).getJSONArray("profiles"); for(int j=0;j<a.length();j++){JSONObject item=a.getJSONObject(j);if(item.getString("sha256").equals(h.toString())){profile=item.getString("id")+" (fingerprint only)";break;}} }
                java.util.Set<String> abis=new java.util.TreeSet<>();try(ZipFile z=new ZipFile(tmp)){java.util.Enumeration<? extends java.util.zip.ZipEntry> entries=z.entries();while(entries.hasMoreElements()){String[] parts=entries.nextElement().getName().split("/");if(parts.length==3&&parts[0].equals("lib")&&parts[2].endsWith(".so"))abis.add(parts[1]);}}
                message="Package: "+p.packageName+"\nVersion: "+p.versionName+"\nArchitectures: "+abis+"\nProfile: "+profile+"\nSHA-256: "+h+"\n\nGame hooks unavailable in this preview.";
            }catch(Exception ex){message="Inspection failed: "+ex.getMessage();} finally{if(tmp!=null)tmp.delete();}
            final String done=message;runOnUiThread(()->{if(!isDestroyed()){report.setText(done);pick.setEnabled(true);}});
        }).start();
    }
}
