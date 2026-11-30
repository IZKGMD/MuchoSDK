package space.muchogdps.sdk;
import android.content.Context;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

final class ModernMods {
    static File directory(Context c)throws IOException{
        File dir=new File(c.getFilesDir(),"modern-mods");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create mod directory");
        return dir;
    }
    static boolean validName(String n){return n!=null&&n.matches("[A-Za-z0-9_-][A-Za-z0-9_.-]{0,44}\\.so");}
    static File[] list(Context c)throws IOException{
        File[] files=directory(c).listFiles(f->f.isFile()&&validName(f.getName()));
        if(files==null)return new File[0];
        Arrays.sort(files,Comparator.comparing(File::getName));return files;
    }
    static boolean enabled(File f){return new File(f.getPath()+".enabled").isFile();}
    static void setEnabled(File f,boolean value)throws IOException{
        if(!f.isFile())throw new IOException("Mod no longer exists");
        File m=new File(f.getPath()+".enabled");
        if(value){if(!m.isFile()&&!m.createNewFile())throw new IOException("Cannot enable");}
        else if(m.exists()&&!m.delete())throw new IOException("Cannot disable");
    }
    static void remove(File f)throws IOException{
        setEnabled(f,false);if(!f.delete())throw new IOException("Cannot remove");
        new File(f.getPath()+".meta").delete();
    }
    static void validate(File file)throws IOException{
        try(RandomAccessFile r=new RandomAccessFile(file,"r")){
            if(r.length()<64||r.length()>32L*1024*1024)throw new IOException("Invalid ELF size");
            byte[] h=new byte[64];r.readFully(h);ByteBuffer b=ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);
            if(h[0]!=0x7f||h[1]!='E'||h[2]!='L'||h[3]!='F'||h[4]!=2||h[5]!=1||h[6]!=1||b.getShort(16)!=3||b.getShort(18)!=183)
                throw new IOException("Requires ARM64 ELF shared library");
            long off=b.getLong(32);int size=b.getShort(54)&65535,count=b.getShort(56)&65535;
            if(off<64||size!=56||count<1||count>256||off>r.length()-(long)size*count)throw new IOException("Invalid ELF headers");
            int loads=0;
            for(int i=0;i<count;i++){
                r.seek(off+(long)i*size);byte[] p=new byte[56];r.readFully(p);
                ByteBuffer q=ByteBuffer.wrap(p).order(ByteOrder.LITTLE_ENDIAN);
                if(q.getInt(0)!=1)continue;
                loads++;long start=q.getLong(8),va=q.getLong(16),fs=q.getLong(32),ms=q.getLong(40),align=q.getLong(48);
                if(start<0||fs<0||ms<fs||start>r.length()-fs||align<16384||(align&(align-1))!=0||((va-start)&16383)!=0)
                    throw new IOException("LOAD segment is not 16 KiB compatible");
            }
            if(loads==0)throw new IOException("No ELF LOAD segments");
        }
    }
    static synchronized File install(Context c,String name,InputStream input)throws IOException{
        if(!validName(name))throw new IOException("Use a .so name with up to 48 ASCII letters, digits, dots or dashes");
        if(list(c).length>=64)throw new IOException("Maximum 64 mods");
        File dir=directory(c),dst=new File(dir,name),tmp=File.createTempFile(".import-",".tmp",dir);
        try{
            if(dst.exists())throw new IOException("Already installed");
            try(FileOutputStream out=new FileOutputStream(tmp)){LocalTestApk.transfer(input,out,32L*1024*1024);}
            validate(tmp);
            if(!tmp.setReadOnly())throw new IOException("Cannot set mod read-only");
            if(!tmp.renameTo(dst))throw new IOException("Cannot install mod");
            return dst;
        }finally{tmp.delete();}
    }
    static String[] metadata(File f){
        File meta=new File(f.getPath()+".meta");
        if(meta.length()>512||!meta.isFile())return new String[]{f.getName(),"","",""};
        try(BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(meta),StandardCharsets.UTF_8))){
            String[] fields=new String[4];
            for(int i=0;i<4;i++){fields[i]=r.readLine();if(fields[i]==null)return new String[]{f.getName(),"","",""};}
            return fields;
        }catch(IOException e){return new String[]{f.getName(),"","",""};}
    }
    static synchronized File installPackage(Context c,InputStream input)throws IOException{
        if(list(c).length>=64)throw new IOException("Maximum 64 mods");
        File dir=directory(c),archive=File.createTempFile(".package-",".tmp",dir),lib=null,meta=null;
        File dst=null,dstMeta=null;boolean metaMoved=false,installed=false;
        try{
            lib=File.createTempFile(".module-",".tmp",dir);meta=File.createTempFile(".metadata-",".tmp",dir);
            try(OutputStream out=new FileOutputStream(archive)){MuchoPackage.copy(input,out,MuchoPackage.MAX_ARCHIVE);}
            MuchoPackage p=MuchoPackage.unpack(archive,lib);
            dst=new File(dir,p.fileName());dstMeta=new File(dst.getPath()+".meta");
            if(dst.exists()||dstMeta.exists()||new File(dst.getPath()+".enabled").exists())throw new IOException("Module ID already installed; remove it first");
            try(OutputStream out=new FileOutputStream(meta)){out.write(p.metadata().getBytes(StandardCharsets.UTF_8));}
            if(!lib.setReadOnly()||!meta.setReadOnly())throw new IOException("Cannot protect module files");
            if(!meta.renameTo(dstMeta))throw new IOException("Cannot install metadata");
            metaMoved=true;
            if(!lib.renameTo(dst))throw new IOException("Cannot install module");
            installed=true;return dst;
        }finally{
            archive.delete();if(lib!=null)lib.delete();if(meta!=null)meta.delete();
            if(metaMoved&&!installed&&dstMeta!=null)dstMeta.delete();
        }
    }
    static File importUri(Context c,Uri uri)throws IOException{
        String name=null;
        try(Cursor cursor=c.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);
        }
        try(InputStream in=c.getContentResolver().openInputStream(uri)){
            if(in==null)throw new IOException("Cannot open mod");
            if(name!=null&&name.toLowerCase(Locale.ROOT).endsWith(".mucho"))return installPackage(c,in);
            return install(c,name,in);
        }
    }
    static void demo(Context c)throws IOException{
        File f=new File(directory(c),"mucho-demo.so");
        if(f.isFile())return;
        try(InputStream in=c.getAssets().open("modern-libs/arm64-v8a/mucho-demo.so")){install(c,f.getName(),in);}
    }
}
