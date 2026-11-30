package space.muchogdps.sdk;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.app.AlertDialog;
import java.util.*;
import android.os.Bundle;
import android.net.Uri;
import android.widget.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.WindowInsets;
import java.io.*;
import java.security.MessageDigest;
import java.util.zip.ZipFile;
import org.json.*;

/** Read-only APK identification and launch of an already installed game. */
public final class MainActivity extends Activity {
    private TextView report;
    private Button pick;
    private String inspectedPackage;
    private static final int PICK = 1, MOD = 2, PROBE_INPUT=3, PROBE_OUTPUT=4, MOD_NATIVE=5, LEGACY_ARM_INPUT=6, MOD_ARM32=7, LOCAL_NG_AUDIO=8;
    private int pendingNgId;
    private android.media.MediaPlayer ngPreview;
    private Uri probeInput;
    private boolean preparingProbe=false;
    private LinearLayout layout, content;
    private String lastReport="No APK inspected.";
    private LaunchDebug debug;
    private String selectedTab="Games";
    private boolean inspecting=false;
    private boolean legacyArmInspecting=false;
    private TextView legacyStatus;
    private boolean exportingLegacy=false;
    private final int bg=0xff101017, panel=0xff21192e, fg=0xfff3f0f8, accent=0xffba9cee;
    private int dp(int value){return (int)(value*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    private GradientDrawable rounded(int color){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(7));d.setStroke(dp(1),0xff3c354a);return d;
    }
    private Button action(String label,View.OnClickListener listener){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(fg);b.setBackground(rounded(panel));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(52));params.setMargins(0,dp(6),0,dp(6));b.setLayoutParams(params);
        b.setOnClickListener(listener);return b;
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if(state!=null)pendingNgId=state.getInt("pending_ng_id",0);
        debug=new LaunchDebug(this);
        lastReport=getPreferences(MODE_PRIVATE).getString("last_apk_report","No APK inspected.");
        debug.log("LAUNCHER_START", "pid="+android.os.Process.myPid()+" | "+NativeBridge.status());
        layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setBackgroundColor(bg);layout.setPadding(dp(20),dp(20),dp(20),dp(12));
        layout.setOnApplyWindowInsetsListener((view,insets)->{
            view.setPadding(dp(20),dp(20)+insets.getSystemWindowInsetTop(),dp(20),dp(12)+insets.getSystemWindowInsetBottom());return insets;
        });
        layout.addView(text("MuchoSDK",28,fg,true));
        layout.addView(text("ONE SDK. EVERY VERSION.   •   0.7.1 LEGACY ARM32 PREVIEW",12,accent,true));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(0,dp(16),0,dp(8));scroll.addView(content);
        layout.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout nav=new LinearLayout(this);nav.setOrientation(LinearLayout.HORIZONTAL);
        for(String name:new String[]{"Games","Mods","SDK","Debug"}){
            Button b=action(name,v->{if(name.equals("Games"))games();else if(name.equals("Mods"))mods();else if(name.equals("SDK"))diagnostics();else debugPage();});
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(48),1);params.setMargins(dp(2),0,dp(2),0);nav.addView(b,params);
        }
        layout.addView(nav);setContentView(layout);games();
    }
    private void games(){
        selectedTab="Games";
        content.removeAllViews();content.addView(text("Game library",24,fg,true));
        content.addView(text("Original and renamed GDPS clients",14,accent,false));
        pick=action("Inspect game APK",v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK);});
        pick.setEnabled(!inspecting);content.addView(pick);
        if(android.os.Build.VERSION.SDK_INT<=27)content.addView(action("Launch with MuchoSDK (GD 1.81 x86)",v->chooseGame(true)));
        if(android.os.Build.VERSION.SDK_INT>=30){
            content.addView(action("Launch GD 2.209 with MuchoSDK (ARM64)",v->chooseModernGame(true)));
            content.addView(action("Modern ARM64 compatibility test",v->chooseModernGame(false)));
            content.addView(action("Last hosted session report",v->showModernReport()));
        }
        if(ArmbatBridge.supported()){
            content.addView(text("Legacy ARM32 • external compatibility backend",15,accent,true));
            Button legacy=action("Import old GD APK into Armbat",v->chooseLegacyArm());
            legacy.setEnabled(!legacyArmInspecting);content.addView(legacy);
            content.addView(action("Open Armbat library",v->openLegacyBackend()));
            if(integratedLegacy())addLegacyDiagnostics();
            content.addView(text("Experimental launch only. No in-game MuchoSDK on ARM32 yet. Armbat keeps its own game saves.",13,fg,false));
        }
        content.addView(action("Launch without SDK",v->chooseGame(false)));
        content.addView(action("Prepare legacy test APK (FrameProbe)",v->{
            if(preparingProbe){Toast.makeText(this,"A test build is already running",Toast.LENGTH_SHORT).show();return;}
            new AlertDialog.Builder(this).setTitle("Create separate test APK?")
                .setMessage("For an authorized local copy of GD 1.81 only. The original is unchanged. The output uses a different test signature and cannot update your original installation. Use a disposable emulator with backed-up saves. This tests the in-game frame callback; it does not draw a menu yet.")
                .setNegativeButton("Cancel",null).setPositiveButton("Choose APK",(d,w)->{
                    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
                    startActivityForResult(i,PROBE_INPUT);
                }).show();
        }));
        content.addView(text("Standalone host preview: exact GD 2.209 ARM64 build, original APK unchanged. Separate saves. No Geode.",13,accent,false));
        report=text(inspecting?"Inspecting…":lastReport,14,fg,false);report.setTextIsSelectable(true);report.setPadding(dp(12),dp(12),dp(12),dp(12));report.setBackground(rounded(panel));content.addView(report);
    }
    private void diagnostics(){
        selectedTab="SDK";
        content.removeAllViews();content.addView(text("Runtime diagnostics",24,fg,true));
        content.addView(text(NativeBridge.status(),15,fg,false));
        content.addView(text("APK inspection",20,accent,true));content.addView(text(lastReport,14,fg,false));
    }
    private JSONArray registry(){
        try{return new JSONArray(getPreferences(MODE_PRIVATE).getString("mods","[]"));}catch(JSONException ex){return new JSONArray();}
    }
    private void save(JSONArray items){getPreferences(MODE_PRIVATE).edit().putString("mods",items.toString()).apply();}
    private void mods(){
        selectedTab="Mods";
        content.removeAllViews();content.addView(text("Local mod library",24,fg,true));
        content.addView(text("Native ARM64 mods run inside GD 2.209. Install trusted code only. Changes apply after closing and relaunching the host.",14,accent,false));
        content.addView(action("Import mod (.mucho / .so)",v->new AlertDialog.Builder(this).setTitle("Trusted native code only")
            .setMessage("A native mod runs with MuchoSDK app permissions and can access its hosted game data. Imported modules are disabled until explicitly enabled.")
            .setNegativeButton("Cancel",null).setPositiveButton("Choose file",(d,w)->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),MOD_NATIVE)).show()));
        content.addView(action("Install bundled demo mod",v->{try{ModernMods.demo(this);mods();}catch(IOException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}}));
        try{
            File[] nativeMods=ModernMods.list(this);
            if(nativeMods.length==0)content.addView(text("No native mods installed.",14,fg,false));
            for(File f:nativeMods){
                Switch toggle=new Switch(this);String[] meta=ModernMods.metadata(f);toggle.setText(meta[0]+(meta[1].isEmpty()?"":"  v"+meta[1]));toggle.setTextColor(fg);toggle.setChecked(ModernMods.enabled(f));
                toggle.setOnCheckedChangeListener((b,checked)->{try{ModernMods.setEnabled(f,checked);}catch(IOException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();mods();}});
                content.addView(toggle);
                if(!meta[2].isEmpty())content.addView(text("By "+meta[2]+" · "+meta[3],13,fg,false));
                content.addView(action("Remove "+meta[0],v->new AlertDialog.Builder(this).setTitle("Remove mod?").setMessage("Applies on next hosted launch.").setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{try{ModernMods.remove(f);mods();}catch(IOException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}}).show()));
            }
        }catch(IOException e){content.addView(text(e.getMessage(),14,fg,false));}
        content.addView(text("Legacy metadata registry (not executable)",16,accent,true));
        content.addView(text("GD 1.81 ARM32 plugins",20,fg,true));
        content.addView(action("Newgrounds local audio",v->localNgDialog()));
        content.addView(action("Configure music API",v->{
            EditText url=new EditText(this);url.setSingleLine(true);url.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
            url.setHint(LegacySongApi.DEFAULT_ENDPOINT);url.setText(LegacySongApi.get(this));
            new AlertDialog.Builder(this).setTitle("MuchoCore music API").setMessage("Enter your HTTPS music-library.php endpoint. Empty disables lookup. Restart the legacy game to apply.")
                .setView(url).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{try{LegacySongApi.set(this,url.getText().toString());Toast.makeText(this,"API setting saved",Toast.LENGTH_SHORT).show();}catch(IOException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}}).show();
        }));
        content.addView(action("Find song by YouTube link",v->{
            EditText link=new EditText(this);link.setSingleLine(true);link.setHint("https://youtu.be/...");
            new AlertDialog.Builder(this).setTitle("Find authorized audio").setMessage("Find a recording already approved in the catalog and use its Custom ID inside the game. No audio is extracted from YouTube.")
                .setView(link).setNegativeButton("Cancel",null).setPositiveButton("Find",(d,w)->{
                    String value=link.getText().toString(),server=LegacySongApi.get(this);
                    new Thread(()->{LegacySongApi.Result r=LegacySongApi.lookupYoutube(server,value);
                        runOnUiThread(()->{if(!isDestroyed())new AlertDialog.Builder(this).setTitle("Music lookup").setMessage(r.message).setPositiveButton("OK",null).show();});
                    },"mucho-youtube-lookup").start();
                }).show();
        }));
        content.addView(action("Upload audio file (web dashboard)",v->{
            try{
                String server=LegacySongApi.get(this);if(server.isEmpty())throw new IOException("Configure music API first");
                java.net.URL url=new java.net.URL(LegacySongApi.endpoint(server),"/dashboard");
                startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url.toExternalForm())));
            }catch(IOException|RuntimeException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
        }));
        content.addView(action("Import ARM32 .mucho",v->new AlertDialog.Builder(this).setTitle("Trusted native code only")
            .setMessage("ARM32 plugins run with host permissions. Only install trusted packages. Disabled by default; restart the legacy game after enabling.")
            .setNegativeButton("Cancel",null).setPositiveButton("Choose file",(d,w)->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),MOD_ARM32)).show()));
        try{
            for(File module:LegacyMods.list(this)){
                Switch toggle=new Switch(this);toggle.setText(LegacyMods.name(module));toggle.setTextColor(fg);toggle.setChecked(LegacyMods.enabled(module));
                toggle.setOnCheckedChangeListener((b,on)->{try{LegacyMods.enable(module,on);}catch(IOException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();mods();}});
                content.addView(toggle);
                content.addView(action("Remove "+LegacyMods.name(module),v->new AlertDialog.Builder(this).setTitle("Remove ARM32 plugin?").setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{try{LegacyMods.remove(module);mods();}catch(IOException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}}).show()));
            }
        }catch(IOException e){content.addView(text(e.getMessage(),14,fg,false));}
        content.addView(action("Import mod manifest",v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,MOD);}));
        JSONArray items=registry();
        if(items.length()==0)content.addView(text("No mods registered.",16,fg,false));
        for(int i=0;i<items.length();i++){
            final int index=i;JSONObject mod=items.optJSONObject(i);if(mod==null)continue;
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(12),dp(10),dp(12),dp(10));card.setBackground(rounded(panel));
            card.addView(text(mod.optString("name"),20,fg,true));
            card.addView(text(mod.optString("id")+"  •  "+mod.optString("version"),13,accent,false));
            Switch toggle=new Switch(this);toggle.setText("Requested enabled");toggle.setTextColor(fg);toggle.setChecked(mod.optBoolean("enabled"));
            toggle.setOnCheckedChangeListener((b,checked)->{try{mod.put("enabled",checked);save(items);}catch(JSONException ignored){}});card.addView(toggle);
            card.addView(action("Remove",v->{items.remove(index);save(items);mods();}));content.addView(card);
            View spacer=new View(this);content.addView(spacer,new LinearLayout.LayoutParams(1,dp(8)));
        }
    }
    private void stopNgPreview(){
        if(ngPreview!=null){ngPreview.release();ngPreview=null;}
    }
    @Override protected void onStop(){stopNgPreview();super.onStop();}
    @Override protected void onSaveInstanceState(Bundle state){
        state.putInt("pending_ng_id",pendingNgId);super.onSaveInstanceState(state);
    }
    private void localNgDialog(){
        EditText input=new EditText(this);input.setSingleLine(true);input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setHint("Newgrounds ID");
        new AlertDialog.Builder(this).setTitle("Newgrounds local audio")
            .setMessage("Open the original song page, or select an MP3 you are permitted to use. Local audio stays on this device. Game playback is not connected yet.")
            .setView(input).setNegativeButton("Cancel",null)
            .setPositiveButton("Continue",(d,w)->{
                try{localNgActions(LegacyLocalAudio.id(input.getText().toString()));}
                catch(IOException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
            }).show();
    }
    private void localNgActions(int id)throws IOException{
        File f=LegacyLocalAudio.file(this,id);
        String[] choices=f.isFile()?new String[]{"Open official page","Import permitted MP3","Preview cached MP3","Delete cached MP3"}:
            new String[]{"Open official page","Import permitted MP3"};
        new AlertDialog.Builder(this).setTitle("NG "+id+(f.isFile()?" • cached":" • not cached")).setItems(choices,(d,w)->{
            try{
                if(w==0)startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(LegacyLocalAudio.page(id))));
                else if(w==1){
                    pendingNgId=id;
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/mpeg").addCategory(Intent.CATEGORY_OPENABLE),LOCAL_NG_AUDIO);
                }else if(w==2){
                    stopNgPreview();
                    android.media.MediaPlayer mp=new android.media.MediaPlayer();ngPreview=mp;
                    try{
                        mp.setDataSource(f.getAbsolutePath());
                        mp.setOnPreparedListener(x->{if(ngPreview==x)x.start();});
                        mp.setOnCompletionListener(x->{if(ngPreview==x)stopNgPreview();});
                        mp.setOnErrorListener((x,what,extra)->{if(ngPreview==x)stopNgPreview();Toast.makeText(this,"Audio preview failed",Toast.LENGTH_LONG).show();return true;});
                        mp.prepareAsync();
                        new AlertDialog.Builder(this).setTitle("Preview NG "+id).setMessage("Local preview only")
                            .setPositiveButton("Stop",(a,b)->stopNgPreview()).setOnDismissListener(a->stopNgPreview()).show();
                    }catch(Exception e){stopNgPreview();throw e;}
                }else if(w==3){
                    stopNgPreview();if(!f.delete())throw new IOException("Could not remove cache file");
                    Toast.makeText(this,"Removed",Toast.LENGTH_SHORT).show();
                }
            }catch(Exception e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
        }).setNegativeButton("Close",null).show();
    }
    private void importMod(Uri uri){
        new Thread(()->{
            String error=null; JSONObject manifest=null;
            try(InputStream source=getContentResolver().openInputStream(uri);java.util.zip.ZipInputStream zip=new java.util.zip.ZipInputStream(source)){
                java.util.zip.ZipEntry entry;int count=0;
                while((entry=zip.getNextEntry())!=null){
                    if(++count>128)throw new IOException("Too many entries before manifest");
                    if(!entry.getName().equals("mod.json"))throw new IOException("Place mod.json first in archive");
                    ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;
                    while((n=zip.read(b))!=-1){if(out.size()+n>65536)throw new IOException("Manifest too large");out.write(b,0,n);}
                    JSONObject raw=new JSONObject(out.toString("UTF-8"));
                    String id=raw.getString("id"),name=raw.getString("name"),version=raw.getString("version");
                    if(!id.matches("[a-zA-Z0-9_.-]{1,100}")||name.length()==0||name.length()>120||version.length()==0||version.length()>40)throw new IOException("Invalid mod metadata");
                    manifest=new JSONObject().put("id",id).put("name",name).put("version",version).put("enabled",false);break;
                }
                if(manifest==null)throw new IOException("Missing mod.json");
            }catch(Exception ex){error=ex.getMessage();}
            final JSONObject result=manifest;final String reason=error;
            runOnUiThread(()->{if(isDestroyed())return;if(result==null){Toast.makeText(this,"Import failed: "+reason,Toast.LENGTH_LONG).show();return;}
                JSONArray items=registry();for(int j=0;j<items.length();j++){JSONObject item=items.optJSONObject(j);if(item!=null&&item.optString("id").equals(result.optString("id"))){Toast.makeText(this,"Mod already registered",Toast.LENGTH_LONG).show();return;}}
                items.put(result);save(items);mods();
            });
        }).start();
    }
    @Override protected void onActivityResult(int req,int result,Intent data) {
        super.onActivityResult(req,result,data);
        if(req==LOCAL_NG_AUDIO){
            final int id=pendingNgId;pendingNgId=0;
            if(result!=RESULT_OK||data==null||data.getData()==null||id<=0)return;
            final Uri uri=data.getData();
            new Thread(()->{
                String msg;
                try{LegacyLocalAudio.store(getApplicationContext(),id,uri);msg="Cached locally: NG "+id;}
                catch(Exception e){msg="Import failed: "+e.getMessage();}
                final String done=msg;runOnUiThread(()->{if(!isDestroyed())Toast.makeText(this,done,Toast.LENGTH_LONG).show();});
            },"mucho-ng-local-import").start();return;
        }
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(req==LEGACY_ARM_INPUT){inspectLegacyArm(data.getData());return;}
        if(req==PROBE_INPUT){
            probeInput=data.getData();
            try{getContentResolver().takePersistableUriPermission(probeInput,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException ignored){}
            Intent out=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/vnd.android.package-archive").addCategory(Intent.CATEGORY_OPENABLE);
            out.putExtra(Intent.EXTRA_TITLE,"GD-1.81-MuchoSDK-FrameProbe-test.apk");
            startActivityForResult(out,PROBE_OUTPUT);return;
        }
        if(req==PROBE_OUTPUT){if(probeInput==null){Toast.makeText(this,"Select the source again",Toast.LENGTH_LONG).show();return;}prepareProbe(probeInput,data.getData());return;}
        if(req==MOD_ARM32){
            final Uri uri=data.getData();
            new Thread(()->{String msg;try{msg="Installed (disabled): "+LegacyMods.name(LegacyMods.install(this,uri));}catch(Exception e){msg="Import failed: "+e.getMessage();}
                final String done=msg;runOnUiThread(()->{if(!isDestroyed()){Toast.makeText(this,done,Toast.LENGTH_LONG).show();if("Mods".equals(selectedTab))mods();}});}).start();return;
        }
        if(req==MOD_NATIVE){
            Uri uri=data.getData();
            new Thread(()->{String msg;try{msg="Installed (disabled): "+ModernMods.metadata(ModernMods.importUri(this,uri))[0];}catch(Exception e){msg="Import failed: "+e.getMessage();}
                final String resultText=msg;runOnUiThread(()->{if(!isDestroyed()){Toast.makeText(this,resultText,Toast.LENGTH_LONG).show();if("Mods".equals(selectedTab))mods();}});}).start();return;
        }
        if(req==MOD){importMod(data.getData());return;}
        if(req!=PICK)return;
        Uri uri=data.getData(); inspectedPackage=null; inspecting=true;debug.log("APK_INSPECT_START","Read-only APK analysis");if(pick!=null)pick.setEnabled(false);if(report!=null)report.setText("Inspecting…");
        new Thread(()->{ String message; String candidate=null; File tmp=null;
            try {
                tmp=File.createTempFile("inspect-",".apk",getCacheDir()); MessageDigest digest=MessageDigest.getInstance("SHA-256");
                try(InputStream in=getContentResolver().openInputStream(uri); OutputStream out=new FileOutputStream(tmp)) {
                    if(in==null)throw new IOException("Cannot open file"); byte[] buf=new byte[65536]; int n; long count=0;
                    while((n=in.read(buf))!=-1){count+=n;if(count>1024L*1024*1024)throw new IOException("APK exceeds 1 GiB limit"); digest.update(buf,0,n);out.write(buf,0,n);}
                }
                StringBuilder h=new StringBuilder();for(byte b:digest.digest())h.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
                PackageInfo p=getPackageManager().getPackageArchiveInfo(tmp.getPath(),0);
                if(p==null)throw new IOException("Not a readable Android APK");
                String appLabel=p.packageName;
                if(p.applicationInfo!=null) {
                    p.applicationInfo.sourceDir=tmp.getAbsolutePath();
                    p.applicationInfo.publicSourceDir=tmp.getAbsolutePath();
                    try { appLabel=getPackageManager().getApplicationLabel(p.applicationInfo).toString(); } catch(RuntimeException ignored) {}
                }
                String profile="Unknown build";
                try(InputStream in=getAssets().open("catalog.json")){ ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
                    JSONArray a=new JSONObject(out.toString("UTF-8")).getJSONArray("profiles"); for(int j=0;j<a.length();j++){JSONObject item=a.getJSONObject(j);if(item.getString("sha256").equals(h.toString())){profile=item.getString("id")+" (fingerprint only)";break;}} }
                boolean cocos=false; java.util.Set<String> abis=new java.util.TreeSet<>();try(ZipFile z=new ZipFile(tmp)){java.util.Enumeration<? extends java.util.zip.ZipEntry> entries=z.entries();while(entries.hasMoreElements()){String[] parts=entries.nextElement().getName().split("/");if(parts.length==3&&parts[0].equals("lib")&&parts[2].endsWith(".so")) {abis.add(parts[1]); if(parts[2].equals("libcocos2dcpp.so")||parts[2].equals("libcocos2d.so")) cocos=true;}}}
                candidate=p.packageName;
                String engine=ElfInspector.inspect(tmp,getCacheDir());
                message="Name: "+appLabel+"\nDetection: "+GameDetection.classify(p.packageName,appLabel,cocos,!profile.equals("Unknown build"))+"\nPackage: "+p.packageName+"\nVersion: "+p.versionName+"\nArchitectures: "+abis+"\nProfile: "+profile+"\nSHA-256: "+h+"\n\nCocos2d exports (static only):"+engine+"\n\nGame hooks unavailable in this preview.";
            }catch(Exception ex){message="Inspection failed: "+ex.getMessage();} finally{if(tmp!=null)tmp.delete();}
            final String done=message, detected=candidate;runOnUiThread(()->{if(!isDestroyed()){inspecting=false;inspectedPackage=detected;lastReport=done;getPreferences(MODE_PRIVATE).edit().putString("last_apk_report",done).apply();debug.log(detected==null?"APK_INSPECT_FAILED":"APK_INSPECT_DONE",done);if("Games".equals(selectedTab))games();else if("Debug".equals(selectedTab))debugPage();else if("Mods".equals(selectedTab))mods();}});
        }).start();
    }

    private void chooseGame(boolean hosted) {
        PackageManager pm=getPackageManager();
        Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Map<String,String> all=new TreeMap<>(), likely=new TreeMap<>();
        for(ResolveInfo ri:pm.queryIntentActivities(query,0)) {
            String pkg=ri.activityInfo.packageName;
            if(pkg.equals(getPackageName()))continue;
            String label=ri.loadLabel(pm).toString();
            all.put(pkg,label);
            if(GameDetection.matches(pkg)||GameDetection.matches(label)||pkg.equals(inspectedPackage))likely.put(pkg,label);
        }
        if(inspectedPackage!=null && pm.getLaunchIntentForPackage(inspectedPackage)!=null) {
            all.putIfAbsent(inspectedPackage,inspectedPackage);
            likely.putIfAbsent(inspectedPackage,all.get(inspectedPackage));
        }
        if(likely.isEmpty()) showChoices(all,false,hosted);
        else showChoices(likely,true,hosted);
    }
    private void showChoices(Map<String,String> choices,boolean filtered,boolean hosted) {
        if(choices.isEmpty()){Toast.makeText(this,"No launchable applications found",Toast.LENGTH_LONG).show();return;}
        List<String> ids=new ArrayList<>(choices.keySet());
        String[] labels=new String[ids.size()];
        for(int i=0;i<ids.size();i++)labels[i]=choices.get(ids.get(i))+"\n"+ids.get(i);
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(filtered?"Detected GD candidates":"Select custom client manually")
            .setItems(labels,(d,i)->{
                if(hosted){
                    String pkg=ids.get(i);
                    debug.log("HOST_REQUEST",debug.describe(pkg));
                    new AlertDialog.Builder(this).setTitle("Experimental hosted launch")
                        .setMessage("Run the selected installed client inside MuchoSDK? Only use a trusted game APK. Unknown fingerprints are allowed after structural checks, but compatibility is not guaranteed. Original game files stay unchanged.")
                        .setNegativeButton("Cancel",null)
                        .setPositiveButton("Launch",(confirmDialog,which)->startActivity(new Intent(this,LegacyHostEntry.class)
                            .putExtra("gamePackage",pkg).putExtra("allowExperimental",true))).show();return;
                }
                Intent launch=getPackageManager().getLaunchIntentForPackage(ids.get(i));
                if(launch==null){Toast.makeText(this,"Application is no longer launchable",Toast.LENGTH_LONG).show();return;}
                String pkg=ids.get(i);
                debug.log("GAME_SELECTED",debug.describe(pkg));
                debug.log("NATIVE_PROBE",NativeBridge.status());
                debug.log("GAME_HOST","NOT_IMPLEMENTED: launching separate installed game process using Android Intent");
                debug.log("MENU_HOOK","NOT_INSTALLED: no game-process bootstrap or MenuLayer hook");
                try{startActivity(launch);debug.log("INTENT_SENT",pkg+" (dispatch only; not proof of game startup)");}catch(RuntimeException ex){debug.log("LAUNCH_FAILED",ex.toString());Toast.makeText(this,"Launch failed: "+ex.getMessage(),Toast.LENGTH_LONG).show();}
            }).setNegativeButton("Cancel",null);
        if(filtered)dialog.setNeutralButton("Show all",(d,w)->{
            Map<String,String> all=new TreeMap<>();
            for(ResolveInfo ri:getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
                if(!ri.activityInfo.packageName.equals(getPackageName()))all.put(ri.activityInfo.packageName,ri.loadLabel(getPackageManager()).toString());
            }
            showChoices(all,false,hosted);
        });
        dialog.show();
    }

    @Override protected void onResume(){
        super.onResume();
        if(debug!=null){debug.log("LAUNCHER_RESUME","pid="+android.os.Process.myPid());if("Debug".equals(selectedTab))debugPage();}
        if(legacyStatus!=null && "Games".equals(selectedTab))refreshLegacyStatus();
    }
    private void debugPage(){
        selectedTab="Debug";content.removeAllViews();
        content.addView(text("Launch debugger",24,fg,true));
        content.addView(text("Legacy host: experimental (see logcat MuchoSDK.Host / MuchoSDK.Game).\nModern ARM64: local native mod loader (experimental).",15,accent,true));
        content.addView(action("Refresh report",v->debugPage()));
        if(integratedLegacy())addLegacyDiagnostics();
        content.addView(action("Share debug report",v->{
            Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain");
            send.putExtra(Intent.EXTRA_SUBJECT,"MuchoSDK 0.3.1 debug");
            send.putExtra(Intent.EXTRA_TEXT,debug.report());
            startActivity(Intent.createChooser(send,"Share debug report"));
        }));
        content.addView(action("Clear log",v->{
            new AlertDialog.Builder(this).setTitle("Clear debug log?").setNegativeButton("Cancel",null)
                .setPositiveButton("Clear",(d,w)->{debug.clear();debugPage();}).show();
        }));
        TextView logs=text(debug.report(),13,fg,false);logs.setTypeface(Typeface.MONOSPACE);logs.setTextIsSelectable(true);logs.setPadding(dp(12),dp(12),dp(12),dp(12));logs.setBackground(rounded(panel));content.addView(logs);
    }

    private boolean integratedLegacy(){
        return ArmbatBridge.supported() && getPackageName().equals(ArmbatBridge.PACKAGE);
    }
    private void refreshLegacyStatus(){
        if(legacyStatus==null)return;
        String status=LegacyReportFormat.status(LegacyReport.read(this));
        legacyStatus.setText("Legacy ARM32: "+status.replace('_',' '));
        legacyStatus.setTextColor(("GUEST_CODE_CONFIRMED".equals(status)||status.startsWith("NATIVE_MENU_")||status.startsWith("NATIVE_PANEL_"))?0xff7de4a1:
            ("GUEST_SMOKE_LOAD_FAILED".equals(status)||"PROBE_SKIPPED".equals(status)?0xffffad9c:accent));
    }
    private void addLegacyDiagnostics(){
        legacyStatus=text("",15,accent,true);
        content.addView(legacyStatus);refreshLegacyStatus();
        content.addView(action("Last ARM32 report",v->{
            refreshLegacyStatus();
            TextView body=text(LegacyReport.read(this),13,fg,false);
            body.setTextColor(0xffdddddd);body.setTextIsSelectable(true);body.setPadding(dp(16),dp(12),dp(16),dp(12));
            body.setTypeface(Typeface.MONOSPACE);
            ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(panel);scroll.addView(body);
            new AlertDialog.Builder(this).setTitle("Legacy ARM32 diagnostics").setView(scroll)
                .setPositiveButton("Close",null).setNeutralButton("Export logs",(d,w)->exportLegacy()).show();
        }));
        content.addView(action("Export logs (Download)",v->exportLegacy()));
        Switch nativeUi=new Switch(this);
        nativeUi.setText("Native GD 1.81 menu (next launch)");
        nativeUi.setTextColor(fg);
        nativeUi.setChecked(LegacyUiSettings.enabled(this));
        nativeUi.setOnCheckedChangeListener((button,enabled)->{
            try{LegacyUiSettings.setEnabled(this,enabled);}
            catch(IOException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
        });
        content.addView(nativeUi);
    }
    private void exportLegacy(){
        if(exportingLegacy)return;
        exportingLegacy=true;
        final String snapshot=LegacyReport.read(this);
        new Thread(()->{
            String result;
            try{result="Saved to "+LegacyReport.export(this,snapshot);}
            catch(IOException|RuntimeException e){result="Export failed: "+e.getMessage();}
            final String message=result;
            runOnUiThread(()->{exportingLegacy=false;if(!isDestroyed())Toast.makeText(this,message,Toast.LENGTH_LONG).show();});
        },"mucho-export").start();
    }

    private void prepareProbe(Uri source,Uri destination){
        if(preparingProbe)return;
        if(source.equals(destination)){Toast.makeText(this,"Choose a different output file",Toast.LENGTH_LONG).show();return;}
        preparingProbe=true;
        debug.log("PROBE_BUILD","Preparing a separate local test APK");
        Toast.makeText(this,"Preparing test APK locally",Toast.LENGTH_LONG).show();
        new Thread(()->{
            String status;
            try{status=LocalTestApk.prepare(this,source,destination);}
            catch(Exception | LinkageError ex){status="FAILED: "+ex.getClass().getSimpleName()+": "+ex.getMessage();}
            final String result=status;
            runOnUiThread(()->{
                preparingProbe=false;
                debug.log("PROBE_BUILD_RESULT",result);
                if(isDestroyed())return;
                new AlertDialog.Builder(this).setTitle("FrameProbe test build").setMessage(result).setPositiveButton("OK",null).show();
            });
        }).start();
    }

    private boolean ensureLegacyBackend(){
        if(!ArmbatBridge.supported())return false;
        if(ArmbatBridge.launcher(this)!=null)return true;
        new AlertDialog.Builder(this).setTitle("Armbat backend is not installed")
            .setMessage("Install the official Armbat v0.1.5 release separately. It uses shared storage for its game library and saves. MuchoSDK does not request any new storage permissions. Open Armbat once to complete its own setup, then return here.")
            .setNegativeButton("Cancel",null).setPositiveButton("Official release",(d,w)->{
                try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(ArmbatBridge.RELEASE)));}
                catch(RuntimeException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
            }).show();
        return false;
    }
    private void openLegacyBackend(){
        if(!ensureLegacyBackend())return;
        try{ArmbatBridge.open(this);}catch(RuntimeException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
    }
    private void chooseLegacyArm(){
        if(legacyArmInspecting||!ensureLegacyBackend())return;
        new AlertDialog.Builder(this).setTitle("Legacy ARM32 backend")
            .setMessage("Choose your own trusted old GD APK. The original stays unchanged. Armbat imports the file into its own library; tap the game there to start. Importing another version of the same package can replace Armbat's existing archive. Back up guest saves first. This is a launch experiment, not a mod loader yet.")
            .setNegativeButton("Cancel",null).setPositiveButton("Choose APK",(d,w)->
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),LEGACY_ARM_INPUT)).show();
    }
    private void inspectLegacyArm(Uri uri){
        if(legacyArmInspecting)return;
        legacyArmInspecting=true;
        debug.log("LEGACY_ARM_PREFLIGHT","Inspecting chosen archive");
        games();
        new Thread(()->{
            String result;boolean ok=false;File tmp=null;
            try{
                tmp=File.createTempFile("legacy-preflight-",".apk",getCacheDir());
                try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(tmp)){
                    LocalTestApk.transfer(in,out,LegacyArmArchive.MAX_BYTES);
                }
                LegacyArmArchive a=LegacyArmArchive.inspect(tmp);
                PackageInfo p=getPackageManager().getPackageArchiveInfo(tmp.getPath(),0);
                if(p==null)throw new IOException("Android could not parse APK manifest");
                result="Package: "+p.packageName+"\nVersion: "+p.versionName+"\n"+a.report();
                ok=true;
            }catch(Exception e){result="FAILED: "+e.getMessage();}
            finally{if(tmp!=null)tmp.delete();}
            final boolean accepted=ok;final String detail=result;
            runOnUiThread(()->{
                legacyArmInspecting=false;
                debug.log(accepted?"LEGACY_ARM_PREFLIGHT_OK":"LEGACY_ARM_PREFLIGHT_FAILED",detail);
                if(isDestroyed())return;
                lastReport=detail;getPreferences(MODE_PRIVATE).edit().putString("last_apk_report",detail).apply();
                if("Games".equals(selectedTab))games();
                AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle(accepted?"ARM32 candidate":"Archive rejected")
                    .setMessage(detail).setNegativeButton("Close",null);
                if(accepted)d.setPositiveButton("Import into Armbat",(dialog,w)->{
                    try{ArmbatBridge.importArchive(this,uri);debug.log("LEGACY_ARM_IMPORT_SENT","Read-only URI handoff; guest launch not verified");}
                    catch(RuntimeException e){debug.log("LEGACY_ARM_IMPORT_FAILED",e.toString());Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}
                });
                d.show();
            });
        }).start();
    }
    private void chooseModernGame(boolean launch){
        Map<String,String> all=new TreeMap<>(), likely=new TreeMap<>();
        PackageManager pm=getPackageManager();
        for(ResolveInfo ri:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
            String pkg=ri.activityInfo.packageName;if(pkg.equals(getPackageName()))continue;
            String label=ri.loadLabel(pm).toString();all.put(pkg,label);
            if(GameDetection.matches(pkg)||GameDetection.matches(label)||pkg.equals(inspectedPackage))likely.put(pkg,label);
        }
        showModernChoices(likely.isEmpty()?all:likely,all,!likely.isEmpty(),launch);
    }
    private void showModernChoices(Map<String,String> choices,Map<String,String> all,boolean filtered,boolean launch){
        if(choices.isEmpty()){Toast.makeText(this,"No launchable apps found",Toast.LENGTH_LONG).show();return;}
        List<String> ids=new ArrayList<>(choices.keySet());String[] labels=new String[ids.size()];
        for(int i=0;i<ids.size();i++)labels[i]=choices.get(ids.get(i))+"\n"+ids.get(i);
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(launch?"Select trusted GD 2.209":"Select game for read-only ARM64 test").setItems(labels,(d,i)->{
            String pkg=ids.get(i);
            debug.log(launch?"MODERN_HOST_REQUEST":"MODERN_PREFLIGHT_REQUEST",pkg);
            if(launch)new AlertDialog.Builder(this).setTitle("Standalone game host — preview")
                .setMessage("Run this trusted installed game inside MuchoSDK. Saves are separate from the original app. Runtime is experimental and may crash. The game APK is not changed.")
                .setNegativeButton("Cancel",null).setPositiveButton("Launch",(confirm,w)->startActivity(new Intent(this,ModernHostEntry.class).putExtra("gamePackage",pkg))).show();
            else startActivity(new Intent(this,ModernPreflightActivity.class).putExtra("gamePackage",pkg));
        }).setNegativeButton("Cancel",null);
        if(filtered)b.setNeutralButton("Show all",(d,w)->showModernChoices(all,all,false,launch));
        b.show();
    }

    private void showModernReport(){
        String report;
        try(java.io.InputStream in=new java.io.FileInputStream(new java.io.File(getFilesDir(),"modern-session.txt"))){
            java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
            LocalTestApk.transfer(in,out,1024*1024);
            report=out.toString("UTF-8");
        }catch(Exception e){report="No hosted session yet: "+e;}
        final String text=report;
        new AlertDialog.Builder(this).setTitle("Modern host session").setMessage(text).setPositiveButton("Close",null)
            .setNeutralButton("Share",(d,w)->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text),"Share host report"))).show();
    }
}
