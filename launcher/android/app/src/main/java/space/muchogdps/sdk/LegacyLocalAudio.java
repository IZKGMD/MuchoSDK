package space.muchogdps.sdk;

import android.content.Context;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import java.io.*;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;

/** Device-private cache of user-selected, permitted recordings. No network or extraction. */
final class LegacyLocalAudio {
    static final long MAX_BYTES=20L*1024*1024;
    static final int MAX_TRACKS=32;
    static int id(String text)throws IOException {
        if(text==null||!text.trim().matches("[1-9][0-9]{0,9}"))throw new IOException("Invalid NG ID");
        try{return Integer.parseInt(text.trim());}catch(NumberFormatException e){throw new IOException("Invalid NG ID",e);}
    }
    static String page(int id)throws IOException{
        if(id<=0)throw new IOException("Invalid NG ID");
        return "https://www.newgrounds.com/audio/listen/"+id;
    }
    static File dir(Context c){return new File(c.getFilesDir(),"ng-local-audio");}
    static File file(Context c,int id)throws IOException{
        if(id<=0)throw new IOException("Invalid NG ID");
        return new File(dir(c),id+".mp3");
    }
    static long copy(InputStream in,OutputStream out,long limit)throws IOException{
        long count=0;byte[] b=new byte[16384];int n;
        while((n=in.read(b))!=-1){
            if(n==0)continue;
            if(n>limit-count)throw new IOException("Audio exceeds size limit");
            out.write(b,0,n);count+=n;
        }
        if(count==0)throw new IOException("Empty audio file");
        return count;
    }
    static void validate(File f)throws IOException{
        MediaExtractor ex=new MediaExtractor();
        try{
            ex.setDataSource(f.getAbsolutePath());
            if(ex.getTrackCount()!=1)throw new IOException("Expected one MP3 audio track");
            MediaFormat format=ex.getTrackFormat(0);
            if(!"audio/mpeg".equals(format.getString(MediaFormat.KEY_MIME)))throw new IOException("Only MP3 is supported");
            if(!format.containsKey(MediaFormat.KEY_DURATION)||format.getLong(MediaFormat.KEY_DURATION)<=0)
                throw new IOException("Invalid audio duration");
        }catch(RuntimeException e){throw new IOException("Unreadable MP3",e);}
        finally{ex.release();}
    }
    static void store(Context c,int id,Uri uri)throws IOException{
        File dir=dir(c),dst=file(c,id);
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create local cache");
        try(RandomAccessFile lockFile=new RandomAccessFile(new File(dir,"cache.lock"),"rw")){
            FileLock lock;
            try{lock=lockFile.getChannel().tryLock();}catch(OverlappingFileLockException e){throw new IOException("Audio import is busy",e);}
            if(lock==null)throw new IOException("Audio import is busy");
            try{
                File[] entries=dir.listFiles((d,name)->name.matches("[1-9][0-9]{0,9}[.]mp3"));
                if(entries==null)throw new IOException("Cannot read cache");
                if(!dst.exists()&&entries.length>=MAX_TRACKS)throw new IOException("Cache full; remove a track first");
                File tmp=File.createTempFile("import-",".tmp",dir);
                try{
                    try(InputStream in=c.getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(tmp)){
                        if(in==null)throw new IOException("Cannot open audio");
                        copy(in,out,MAX_BYTES);out.getFD().sync();
                    }
                    validate(tmp);
                    if(!tmp.renameTo(dst))throw new IOException("Cannot commit audio");
                }finally{tmp.delete();}
            }finally{lock.release();}
        }
    }
}
