package space.muchogdps.sdk;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import org.json.*;

final class MuchoPackage {
    static final String MANIFEST="mod.json", LIBRARY="lib/arm64-v8a/mod.so";
    static final long MAX_LIBRARY=32L*1024*1024, MAX_ARCHIVE=MAX_LIBRARY+65536;
    final String id,name,version,author,description;
    private MuchoPackage(String id,String name,String version,String author,String description){
        this.id=id;this.name=name;this.version=version;this.author=author;this.description=description;
    }
    static String field(JSONObject j,String k,int max)throws JSONException,IOException{
        Object value=j.get(k);
        if(!(value instanceof String))throw new IOException("Invalid "+k);
        String s=(String)value;
        if(s.isEmpty()||s.length()>max||!s.matches("[ -~]+")||!s.equals(s.trim()))throw new IOException("Invalid "+k);
        return s;
    }
    static MuchoPackage manifest(String text)throws IOException{
        try{
            JSONObject j=new JSONObject(text);
            if(!Integer.valueOf(1).equals(j.get("format"))||!Integer.valueOf(1).equals(j.get("abi")))throw new IOException("Unsupported package format or ABI");
            if(!"2.209".equals(j.get("game"))||!"arm64-v8a".equals(j.get("arch")))throw new IOException("Requires GD 2.209 ARM64");
            if(!"46b0e17f6323979f5cd415a8a241269ac384f796a5ef35e668dfe7af3346d0c1".equals(j.get("engine_sha256")))throw new IOException("Incompatible engine fingerprint");
            if(j.has("dependencies")&&j.getJSONArray("dependencies").length()!=0)throw new IOException("Dependencies are not supported in format 1");
            String id=field(j,"id",40);
            if(!id.matches("[a-z0-9][a-z0-9._-]{0,39}"))throw new IOException("Invalid module ID");
            String version=field(j,"version",24);
            if(!version.matches("[0-9]+\\.[0-9]+\\.[0-9]+(?:[-+][A-Za-z0-9.-]+)?"))throw new IOException("Invalid version");
            return new MuchoPackage(id,field(j,"name",48),version,field(j,"author",48),field(j,"description",180));
        }catch(JSONException e){throw new IOException("Invalid mod.json",e);}
    }
    String fileName(){return id+".so";}
    String metadata(){return name+"\n"+version+"\n"+author+"\n"+description+"\n";}
    static void copy(InputStream in,OutputStream out,long max)throws IOException{
        byte[] buf=new byte[8192];long total=0;int n;
        while((n=in.read(buf))!=-1){total+=n;if(total>max)throw new IOException("Package size limit exceeded");out.write(buf,0,n);}
    }
    static MuchoPackage unpack(File archive,File library)throws IOException{
        if(archive.length()>MAX_ARCHIVE)throw new IOException("Package too large");
        try(ZipFile zip=new ZipFile(archive)){
            Set<String> seen=new HashSet<>();
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()){
                ZipEntry e=entries.nextElement();String n=e.getName();
                // Exact whitelist, not arbitrary path extraction.
                if(e.isDirectory()||(!MANIFEST.equals(n)&&!LIBRARY.equals(n))||!seen.add(n))throw new IOException("Unexpected or duplicate package entry");
                long limit=MANIFEST.equals(n)?16384:MAX_LIBRARY;
                if(e.getSize()<0||e.getSize()>limit)throw new IOException("Entry too large");
            }
            if(seen.size()!=2)throw new IOException("Missing mod.json or ARM64 library");
            ByteArrayOutputStream text=new ByteArrayOutputStream();
            try(InputStream in=zip.getInputStream(zip.getEntry(MANIFEST))){copy(in,text,16384);}
            MuchoPackage p=manifest(new String(text.toByteArray(),StandardCharsets.UTF_8));
            try(InputStream in=zip.getInputStream(zip.getEntry(LIBRARY));OutputStream out=new FileOutputStream(library)){copy(in,out,MAX_LIBRARY);}
            ModernMods.validate(library);
            return p;
        }
    }
}
