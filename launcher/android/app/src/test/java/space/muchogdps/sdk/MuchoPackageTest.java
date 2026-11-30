package space.muchogdps.sdk;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
public class MuchoPackageTest {
    static final String JSON="{\"format\":1,\"abi\":1,\"id\":\"mucho.smoke\",\"name\":\"Smoke Test\",\"version\":\"1.0.0\",\"author\":\"MuchoSDK\",\"description\":\"Native test\",\"game\":\"2.209\",\"arch\":\"arm64-v8a\",\"engine_sha256\":\"46b0e17f6323979f5cd415a8a241269ac384f796a5ef35e668dfe7af3346d0c1\"}";
    static byte[] elf(){
        ByteBuffer b=ByteBuffer.allocate(120).order(ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[]{0x7f,69,76,70,2,1,1});b.putShort(16,(short)3);b.putShort(18,(short)183);b.putLong(32,64);b.putShort(54,(short)56);b.putShort(56,(short)1);
        b.putInt(64,1);b.putLong(96,120);b.putLong(104,120);b.putLong(112,16384);return b.array();
    }
    static void entry(ZipOutputStream z,String name,byte[] data)throws IOException{z.putNextEntry(new ZipEntry(name));z.write(data);z.closeEntry();}
    static void archive(File f,String json,String extra,byte[] bin)throws IOException{
        try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(f))){
            entry(z,"mod.json",json.getBytes(StandardCharsets.UTF_8));entry(z,"lib/arm64-v8a/mod.so",bin);
            if(extra!=null)entry(z,extra,new byte[]{1});
        }
    }
    @Test public void acceptsPackage()throws Exception{
        File a=File.createTempFile("mucho",".mucho"),b=File.createTempFile("mucho",".so");
        try{archive(a,JSON,null,elf());MuchoPackage p=MuchoPackage.unpack(a,b);assertEquals("mucho.smoke.so",p.fileName());assertEquals("Smoke Test",p.name);assertEquals(120,b.length());}finally{a.delete();b.delete();}
    }
    @Test public void rejectsInvalidManifest()throws Exception{
        for(String j:new String[]{JSON.replace("mucho.smoke","../bad"),JSON.replace("2.209","2.1"),JSON.replace("\"abi\":1","\"abi\":2"),JSON.replace("arm64-v8a","x86"),JSON.replace("1.0.0","invalid"),JSON.replace("\"format\":1","\"format\":1.5")}){
            try{MuchoPackage.manifest(j);fail(j);}catch(IOException expected){}
        }
    }
    @Test public void rejectsExtraPathAndBadElf()throws Exception{
        File a=File.createTempFile("mucho",".mucho"),b=File.createTempFile("mucho",".so");
        try{
            archive(a,JSON,"../escape",elf());try{MuchoPackage.unpack(a,b);fail();}catch(IOException expected){}
            archive(a,JSON,null,new byte[120]);try{MuchoPackage.unpack(a,b);fail();}catch(IOException expected){}
        }finally{a.delete();b.delete();}
    }
}
