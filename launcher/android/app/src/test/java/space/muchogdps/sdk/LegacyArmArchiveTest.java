package space.muchogdps.sdk;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.util.zip.*;

public class LegacyArmArchiveTest {
    static byte[] elf(int machine,int bits){
        byte[] a=new byte[64];a[0]=0x7f;a[1]='E';a[2]='L';a[3]='F';a[4]=(byte)bits;a[5]=1;a[6]=1;a[16]=3;a[18]=(byte)machine;return a;
    }
    static void entry(ZipOutputStream z,String name,byte[] data)throws IOException{
        z.putNextEntry(new ZipEntry(name));z.write(data);z.closeEntry();
    }
    static File archive(String abi,byte[] engine,boolean modern,boolean manifest)throws IOException{
        File a=File.createTempFile("legacy",".apk");
        try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(a))){
            if(manifest)entry(z,"AndroidManifest.xml",new byte[]{1});
            entry(z,"classes.dex",new byte[]{1});
            entry(z,"lib/"+abi+"/libcocos2dcpp.so",engine);
            if(modern)entry(z,"lib/arm64-v8a/libgame.so",elf(183,2));
        }
        return a;
    }
    @Test public void acceptsBothLegacyAbis()throws Exception{
        for(String abi:new String[]{"armeabi-v7a","armeabi"}){
            File a=archive(abi,elf(40,1),false,true);
            try{LegacyArmArchive r=LegacyArmArchive.inspect(a);assertEquals(abi,r.abi);assertEquals(64,r.engineSha256.length());assertEquals(64,r.apkSha256.length());}
            finally{a.delete();}
        }
    }
    static void reject(File a)throws Exception{
        try{LegacyArmArchive.inspect(a);fail("accepted invalid APK");}catch(IOException expected){}finally{a.delete();}
    }
    @Test public void rejectsWrongAbiAndMalformedArchive()throws Exception{
        reject(archive("x86",elf(3,1),false,true));
        reject(archive("armeabi-v7a",elf(3,1),false,true));
        reject(archive("armeabi-v7a",elf(40,1),true,true));
        reject(archive("armeabi",elf(40,1),false,false));
        reject(archive("armeabi",new byte[4],false,true));
    }
}
