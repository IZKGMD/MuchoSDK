package space.muchogdps.sdk;

import java.io.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;

/** Read-only archive preflight. A match is not proof of runtime compatibility. */
final class LegacyArmArchive {
    static final long MAX_BYTES=512L*1024*1024;
    final String abi, library, engineSha256, apkSha256;
    private LegacyArmArchive(String abi,String library,String engineSha256,String apkSha256){
        this.abi=abi;this.library=library;this.engineSha256=engineSha256;this.apkSha256=apkSha256;
    }
    static String hex(byte[] bytes){
        StringBuilder b=new StringBuilder();
        for(byte v:bytes)b.append(String.format(Locale.ROOT,"%02x",v&255));
        return b.toString();
    }
    static MessageDigest digest() throws IOException{
        try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
    static String hash(InputStream in,long limit)throws IOException{
        MessageDigest md=digest();long total=0;byte[] buf=new byte[65536];int n;
        while((n=in.read(buf))!=-1){total+=n;if(total>limit)throw new IOException("Size limit exceeded");md.update(buf,0,n);}
        return hex(md.digest());
    }
    static String armEngine(ZipFile z,ZipEntry e)throws IOException{
        if(e.getSize()<52||e.getSize()>128L*1024*1024)throw new IOException("Invalid engine size");
        try(DataInputStream in=new DataInputStream(z.getInputStream(e))){
            byte[] h=new byte[52];in.readFully(h);
            if(h[0]!=0x7f||h[1]!='E'||h[2]!='L'||h[3]!='F'||h[4]!=1||h[5]!=1||h[6]!=1||
                h[16]!=3||h[17]!=0||h[18]!=40||h[19]!=0)throw new IOException("Expected ELF32 little-endian ARM shared library");
            MessageDigest md=digest();md.update(h);byte[] b=new byte[65536];long total=h.length;int n;
            while((n=in.read(b))!=-1){total+=n;if(total>128L*1024*1024)throw new IOException("Engine size limit exceeded");md.update(b,0,n);}
            if(total!=e.getSize())throw new IOException("Engine size mismatch");
            return hex(md.digest());
        }
    }
    static LegacyArmArchive inspect(File apk)throws IOException{
        if(apk.length()<1||apk.length()>MAX_BYTES)throw new IOException("APK size out of range");
        String abi=null,library=null,engine=null;
        try(ZipFile z=new ZipFile(apk)){
            Set<String> seen=new HashSet<>();int count=0;
            Enumeration<? extends ZipEntry> entries=z.entries();
            while(entries.hasMoreElements()){
                ZipEntry e=entries.nextElement();
                if(++count>50000||!seen.add(e.getName()))throw new IOException("Too many or duplicate APK entries");
                if(!e.isDirectory()&&e.getName().startsWith("lib/arm64-v8a/")&&e.getName().endsWith(".so"))throw new IOException("APK contains ARM64 code; use the native backend for a supported build");
            }
            if(z.getEntry("AndroidManifest.xml")==null||z.getEntry("classes.dex")==null)throw new IOException("Not a standalone Android APK");
            for(String candidate:new String[]{"armeabi-v7a","armeabi"}){
                for(String name:new String[]{"libcocos2dcpp.so","libcocos2d.so"}){
                    String path="lib/"+candidate+"/"+name;
                    ZipEntry e=z.getEntry(path);
                    if(e!=null&&!e.isDirectory()){
                        abi=candidate;library=path;engine=armEngine(z,e);break;
                    }
                }
                if(abi!=null)break;
            }
            if(abi==null)throw new IOException("No supported ARM32 Cocos2d engine; x86-only builds are not translated");
        }
        try(InputStream in=new FileInputStream(apk)){return new LegacyArmArchive(abi,library,engine,hash(in,MAX_BYTES));}
    }
    String report(){
        return "Guest ABI: "+abi+"\nEngine: "+library+"\nEngine SHA-256: "+engineSha256+"\nAPK SHA-256: "+apkSha256+
            "\nStatic preflight only. In-game MuchoSDK is not yet available in this backend.";
    }
}
