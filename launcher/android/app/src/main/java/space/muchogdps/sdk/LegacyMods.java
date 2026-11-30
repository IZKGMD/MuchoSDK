package space.muchogdps.sdk;
import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** Strictly separate ARMv7 packages. Disabled by default; no shared-storage execution. */
final class LegacyMods {
    static final String SHA="1be5bda845ee019844cc9c2994204f103d89d5106c04532faef38157e2033739";
    static final String LIB="lib/armeabi-v7a/mod.so";
    static final int MAX=16;
    static File root(Context c)throws IOException{
        File r=new File(c.getFilesDir(),"legacy-mods");
        if(!r.isDirectory()&&!r.mkdirs()&&!r.isDirectory())throw new IOException("Cannot create legacy mod folder");
        return r;
    }
    static String id(JSONObject o)throws Exception{
        if(!Integer.valueOf(1).equals(o.get("format"))||!Integer.valueOf(1).equals(o.get("abi"))||
            !"1.81".equals(o.get("game"))||!"armeabi-v7a".equals(o.get("arch"))||!SHA.equals(o.get("engine_sha256")))
            throw new IOException("Requires GD 1.81 build20 ARMv7 / ABI 1");
        String id=MuchoPackage.field(o,"id",40);
        if(!id.matches("[a-z0-9][a-z0-9._-]{0,39}"))throw new IOException("Invalid mod ID");
        String version=MuchoPackage.field(o,"version",24);
        if(!version.matches("[0-9]+\\.[0-9]+\\.[0-9]+"))throw new IOException("Invalid version");
        MuchoPackage.field(o,"name",48);MuchoPackage.field(o,"author",48);MuchoPackage.field(o,"description",180);
        if(o.has("dependencies")&&o.getJSONArray("dependencies").length()!=0)throw new IOException("Dependencies unsupported");
        return id;
    }
    static void validate(File file)throws IOException{
        try(RandomAccessFile r=new RandomAccessFile(file,"r")){
            if(r.length()<52||r.length()>MuchoPackage.MAX_LIBRARY)throw new IOException("Invalid ARM ELF size");
            byte[] h=new byte[52];r.readFully(h);ByteBuffer b=ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);
            if(h[0]!=0x7f||h[1]!='E'||h[2]!='L'||h[3]!='F'||h[4]!=1||h[5]!=1||h[6]!=1||
               b.getShort(16)!=3||b.getShort(18)!=40||(b.getInt(36)&0xff000000)!=0x05000000)throw new IOException("Requires ARMv7 ELF32 EABI5 ET_DYN");
            long off=Integer.toUnsignedLong(b.getInt(28));int sz=b.getShort(42)&65535,n=b.getShort(44)&65535;
            if(off<52||sz!=32||n<1||n>256||off>r.length()-(long)sz*n)throw new IOException("Invalid program headers");
            int loads=0;
            for(int i=0;i<n;i++){
                r.seek(off+(long)i*sz);byte[] p=new byte[32];r.readFully(p);ByteBuffer q=ByteBuffer.wrap(p).order(ByteOrder.LITTLE_ENDIAN);
                if(q.getInt(0)!=1)continue;
                loads++;long start=Integer.toUnsignedLong(q.getInt(4)),va=Integer.toUnsignedLong(q.getInt(8)),fs=Integer.toUnsignedLong(q.getInt(16)),ms=Integer.toUnsignedLong(q.getInt(20)),align=Integer.toUnsignedLong(q.getInt(28));
                if(ms<fs||start>r.length()-fs||align<4096||(align&(align-1))!=0||(start%4096)!=(va%4096))throw new IOException("Invalid ARM ELF load segment");
            }
            if(loads==0)throw new IOException("No load segments");
        }
    }
    static File[] list(Context c)throws IOException{
        File[] a=root(c).listFiles(f->f.isDirectory()&&f.getName().matches("[a-z0-9][a-z0-9._-]{0,39}")&&new File(f,"mod.so").isFile()&&new File(f,"mod.json").isFile());
        if(a==null)return new File[0];Arrays.sort(a,Comparator.comparing(File::getName));return a;
    }
    static boolean enabled(File d){return new File(d,"enabled").isFile();}
    static void enable(File d,boolean yes)throws IOException{
        File marker=new File(d,"enabled");
        if(yes){if(!new File(d,"mod.so").isFile()||(!marker.isFile()&&!marker.createNewFile()))throw new IOException("Cannot enable");}
        else if(marker.exists()&&!marker.delete())throw new IOException("Cannot disable");
    }
    static void remove(File d)throws IOException{
        enable(d,false);for(String n:new String[]{"mod.so","mod.json"}){File p=new File(d,n);if(p.exists()&&!p.delete())throw new IOException("Cannot remove "+n);}
        if(!d.delete())throw new IOException("Cannot remove directory");
    }
    static String name(File d){
        try{return new JSONObject(readText(new File(d,"mod.json"))).getString("name");}catch(Exception e){return d.getName();}
    }
    private static String readText(File f)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=new FileInputStream(f)){MuchoPackage.copy(in,b,16384);}return new String(b.toByteArray(),StandardCharsets.UTF_8);
    }
    static synchronized File install(Context c,Uri uri)throws Exception{
        File r=root(c);if(list(c).length>=MAX)throw new IOException("Maximum 16 ARM32 mods");
        File archive=File.createTempFile(".package-",".zip",r),stage=new File(r,".stage-"+UUID.randomUUID());
        if(!stage.mkdir()){archive.delete();throw new IOException("Cannot stage mod");}
        File lib=new File(stage,"mod.so"),meta=new File(stage,"mod.json");
        try{
            try(InputStream in=c.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(archive)){
                if(in==null)throw new IOException("Cannot open package");MuchoPackage.copy(in,out,MuchoPackage.MAX_ARCHIVE);
            }
            String id;
            try(ZipFile z=new ZipFile(archive)){
                Set<String> seen=new HashSet<>();Enumeration<? extends ZipEntry> e=z.entries();
                while(e.hasMoreElements()){
                    ZipEntry n=e.nextElement();String p=n.getName();
                    if(n.isDirectory()||(!"mod.json".equals(p)&&!LIB.equals(p))||!seen.add(p)||n.getSize()<0||
                       n.getSize()>("mod.json".equals(p)?16384:MuchoPackage.MAX_LIBRARY))throw new IOException("Invalid package entry");
                }
                if(seen.size()!=2)throw new IOException("Missing manifest or ARM32 library");
                try(InputStream in=z.getInputStream(z.getEntry("mod.json"));OutputStream out=new FileOutputStream(meta)){MuchoPackage.copy(in,out,16384);}
                id=id(new JSONObject(readText(meta)));
                try(InputStream in=z.getInputStream(z.getEntry(LIB));OutputStream out=new FileOutputStream(lib)){MuchoPackage.copy(in,out,MuchoPackage.MAX_LIBRARY);}
            }
            validate(lib);
            if(!lib.setReadOnly()||!meta.setReadOnly())throw new IOException("Cannot protect package");
            File dest=new File(r,id);if(dest.exists()||!stage.renameTo(dest))throw new IOException("Mod already installed or cannot publish");
            return dest;
        }finally{archive.delete();lib.delete();meta.delete();stage.delete();}
    }
    static List<File> stage(Context c,File session)throws IOException{
        List<File> result=new ArrayList<>();
        for(File d:list(c)){
            if(!enabled(d))continue;if(result.size()>=MAX)break;
            File src=new File(d,"mod.so"),dst=new File(session,d.getName()+".so");
            try{
                if(!id(new JSONObject(readText(new File(d,"mod.json")))).equals(d.getName()))continue;
                try(InputStream in=new FileInputStream(src);FileOutputStream out=new FileOutputStream(dst)){
                    if(!dst.setReadOnly())throw new IOException("Cannot protect staged module");
                    MuchoPackage.copy(in,out,MuchoPackage.MAX_LIBRARY);out.getFD().sync();
                }
                validate(dst);result.add(dst);
            }catch(Exception e){dst.delete();android.util.Log.w("MuchoSDK.Legacy","Skipped mod "+d.getName(),e);}
        }
        return result;
    }
}
