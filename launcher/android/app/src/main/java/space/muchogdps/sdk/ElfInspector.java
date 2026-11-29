package space.muchogdps.sdk;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.util.*;
import java.util.zip.*;

final class ElfInspector {
    private static final String[] SYMBOLS={
        "_ZN7cocos2d10CCDirector14sharedDirectorEv",
        "_ZN7cocos2d10CCDirector15getRunningSceneEv",
        "_ZN7cocos2d6CCNode6createEv",
        "_ZN7cocos2d6CCNode8addChildEPS0_",
        "_ZN7cocos2d7CCScene6createEv",
        "_ZN7cocos2d6CCMenu6createEv",
        "_ZN7cocos2d8CCSprite6createEv"
    };
    private static final String[] NAMES={"Director","Running scene","Node creation","Add child","Scene creation","Menu creation","Sprite creation"};
    private static class Reader {
        final ByteBuffer data; final long size; final boolean little,wide;
        Reader(File path) throws IOException {
            try(RandomAccessFile f=new RandomAccessFile(path,"r")) {
                size=f.length();
                if(size<6||size>Integer.MAX_VALUE)throw new IOException("Invalid ELF size");
                data=f.getChannel().map(FileChannel.MapMode.READ_ONLY,0,size);
            }
            if(data.getInt(0)!=0x7f454c46)throw new IOException("Invalid ELF");
            int c=data.get(4),e=data.get(5);
            if((c!=1&&c!=2)||(e!=1&&e!=2))throw new IOException("Unsupported ELF format");
            little=e==1;wide=c==2;
            data.order(little?ByteOrder.LITTLE_ENDIAN:ByteOrder.BIG_ENDIAN);
        }
        long read(long off,int n)throws IOException {
            if(off<0||off>size-n)throw new IOException("ELF offset out of range");
            int index=(int)off;
            long v;
            switch(n){
                case 1: v=data.get(index)&0xff;break;
                case 2: v=data.getShort(index)&0xffff;break;
                case 4: v=data.getInt(index)&0xffffffffL;break;
                case 8: v=data.getLong(index);break;
                default: throw new IOException("Unsupported ELF field width");
            }
            if(v<0)throw new IOException("ELF value out of range");return v;
        }
        long offset(long a,long b)throws IOException {if(a<0||b<0||a>size||b>size-a)throw new IOException("ELF bounds");return a+b;}
        String name(long start,long max)throws IOException {
            if(start<0||max<0||start>size||max>size-start)throw new IOException("String bounds");
            StringBuilder b=new StringBuilder();
            for(int i=0;i<Math.min(max,512);i++){int c=data.get((int)start+i)&0xff;if(c==0)return b.toString();b.append((char)c);}
            return "";
        }
    }
    static Set<String> exported(File file)throws IOException {
        return exported(file,new HashSet<>(Arrays.asList(SYMBOLS)),false);
    }
    static Set<String> exported(File file,Set<String> wanted,boolean requireX86)throws IOException {
        Reader r=new Reader(file);
        if(requireX86 && (r.wide || !r.little || r.read(16,2)!=3 || r.read(18,2)!=3))
            throw new IOException("Expected a little-endian x86 ELF shared object");
        int word=r.wide?8:4;
        long sh=r.read(r.wide?40:32,word), es=r.read(r.wide?58:46,2), count=r.read(r.wide?60:48,2);
        Set<String> found=new HashSet<>();
        if(sh==0||count==0)throw new IOException("No ordinary ELF section table");
        if(es<(r.wide?64:40)||count>65535||es*count>r.size-sh)throw new IOException("Invalid section table");
        for(long i=0;i<count;i++){
            long s=sh+i*es;
            if(r.read(s+4,4)!=11)continue; // SHT_DYNSYM
            long off=r.read(s+(r.wide?24:16),word), len=r.read(s+(r.wide?32:20),word);
            long link=r.read(s+(r.wide?40:24),4), step=r.read(s+(r.wide?56:36),word);
            if(link>=count||step<(r.wide?24:16)||len/step>2000000||len>r.size-off)throw new IOException("Invalid symbol table");
            long str=sh+link*es, base=r.read(str+(r.wide?24:16),word), bytes=r.read(str+(r.wide?32:20),word);
            if(bytes>r.size-base)throw new IOException("Invalid string table");
            for(long j=0;j<len/step;j++){
                long pos=off+j*step, index=r.read(pos,4);
                int info=(int)r.read(pos+(r.wide?4:12),1), other=(int)r.read(pos+(r.wide?5:13),1);
                long section=r.read(pos+(r.wide?6:14),2);
                if(index>=bytes||section==0||((info>>4)!=1&&(info>>4)!=2)||((info&15)!=2&&(info&15)!=10)||((other&3)!=0&&(other&3)!=3))continue;
                String name=r.name(r.offset(base,index),bytes-index);
                if(wanted.contains(name))found.add(name);
                if(found.size()==wanted.size())return found;
            }
        }
        return found;
    }
    static String inspect(File apk,File cache)throws IOException {
        StringBuilder out=new StringBuilder();
        try(ZipFile zip=new ZipFile(apk)){
            Enumeration<? extends ZipEntry> entries=zip.entries();
            int libraries=0;
            while(entries.hasMoreElements()){
                ZipEntry e=entries.nextElement();String[] p=e.getName().split("/");
                if(p.length!=3||!p[0].equals("lib")||!(p[2].equals("libcocos2dcpp.so")||p[2].equals("libcocos2d.so")))continue;
                if(++libraries>12)throw new IOException("Too many engine libraries");
                File tmp=File.createTempFile("cocos-",".so",cache);
                try {
                    try(InputStream in=zip.getInputStream(e); OutputStream dest=new FileOutputStream(tmp)){
                        byte[] b=new byte[65536];int n;long size=0;
                        while((n=in.read(b))!=-1){size+=n;if(size>256L*1024*1024)throw new IOException("Engine library too large");dest.write(b,0,n);}
                    }
                    Set<String> names=exported(tmp);
                    out.append("\n").append(p[1]).append(": ").append(names.size()).append("/7 exports");
                    for(int i=0;i<SYMBOLS.length;i++)out.append("\n  ").append(names.contains(SYMBOLS[i])?"+ ":"- ").append(NAMES[i]);
                }catch(IOException ex){out.append("\n").append(p[1]).append(": ").append(ex.getMessage());}
                finally{tmp.delete();}
            }
            if(libraries==0)out.append("\nNo recognized Cocos2d library in this APK.");
        }
        return out.toString();
    }
}
