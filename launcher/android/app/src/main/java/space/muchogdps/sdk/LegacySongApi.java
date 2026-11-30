package space.muchogdps.sdk;

import android.content.Context;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

/** MuchoCore metadata API. No stock music replacement, playback or download. */
final class LegacySongApi {
    private static final String SETTINGS="legacy-song-api.txt";
    static final String DEFAULT_ENDPOINT="https://muchogdps.space/api/v2/music-library.php";
    static final int OK=0,UNCONFIGURED=1,NOT_FOUND=2,UNAVAILABLE=3,INVALID=4;
    static final class Result {
        final int status;final String message;
        Result(int status,String message){this.status=status;this.message=message;}
    }
    static URL endpoint(String value)throws IOException{
        try{
            URL u=new URL(value.trim());
            if(!"https".equals(u.getProtocol())||u.getHost().isEmpty()||u.getUserInfo()!=null||
                u.getQuery()!=null||u.getRef()!=null||!u.getPath().matches("(?:/[A-Za-z0-9_-]+)*/music-library[.]php"))
                throw new IOException("Use an HTTPS URL ending in /music-library.php");
            return u;
        }catch(MalformedURLException e){throw new IOException("Invalid music API URL",e);}
    }
    static String get(Context c){
        File f=new File(c.getFilesDir(),SETTINGS);
        if(!f.exists())return DEFAULT_ENDPOINT;
        try(InputStream in=new FileInputStream(f)){
            ByteArrayOutputStream b=new ByteArrayOutputStream();MuchoPackage.copy(in,b,2048);
            return endpoint(new String(b.toByteArray(),StandardCharsets.UTF_8)).toExternalForm();
        }catch(IOException e){return "";}
    }
    static void set(Context c,String value)throws IOException{
        File dst=new File(c.getFilesDir(),SETTINGS);
        String url=value.trim().isEmpty()?"":endpoint(value).toExternalForm();
        if(url.length()>2048)throw new IOException("API URL too long");
        File tmp=File.createTempFile("song-api-",".tmp",c.getFilesDir());
        try{
            try(FileOutputStream out=new FileOutputStream(tmp)){out.write(url.getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
            if(!tmp.renameTo(dst))throw new IOException("Cannot save API URL");
        }finally{tmp.delete();}
    }
    static URL lookupUrl(URL base,int source,int id)throws IOException{
        if((source!=0&&source!=1)||id<=0)throw new IOException("Invalid song reference");
        return new URL(base.toExternalForm()+"?op="+(source==0?"newgrounds":"muchocore")+"&id="+id);
    }
    private static int positive(JSONObject j,String key)throws JSONException,IOException{
        Object v=j.get(key);if(!(v instanceof Integer)&&!(v instanceof Long))throw new IOException("Invalid "+key);
        long n=((Number)v).longValue();if(n<=0||n>2147483647L)throw new IOException("Invalid "+key);return (int)n;
    }
    static String label(String s,int max){
        StringBuilder b=new StringBuilder();for(int i=0;i<s.length()&&b.length()<max;i++){
            char c=s.charAt(i);b.append(c>=32&&c<=126?c:'?');
        }return b.toString().trim();
    }
    static Result parse(String json,int source,int id)throws Exception{
        if((source!=0&&source!=1)||id<=0)throw new IOException("Invalid request");
        JSONObject o=new JSONObject(json);
        if(!Integer.valueOf(1).equals(o.get("version")))throw new IOException("Unsupported API version");
        JSONObject track=o.getJSONObject("track");
        int local=positive(track,"id");int bytes=positive(track,"bytes");
        if(bytes>64*1024*1024||!track.getString("sha256").matches("[a-f0-9]{64}")||
            !track.getString("url").matches("/music/[A-Za-z0-9][A-Za-z0-9_-]{0,99}[.]mp3"))throw new IOException("Invalid song metadata");
        if(!track.has("source"))throw new IOException("Missing source");
        if(source==0){
            JSONObject ng=track.getJSONObject("source");
            if(!"newgrounds".equals(ng.getString("provider"))||positive(ng,"id")!=id)throw new IOException("Newgrounds ID mismatch");
        }else if(!track.isNull("source")||local!=id)throw new IOException("Custom ID mismatch");
        String title=label(track.getString("title"),25),artist=label(track.getString("artist"),15);
        if(title.isEmpty())throw new IOException("Missing song title");
        return new Result(OK,title+(artist.isEmpty()?"":" / "+artist));
    }
    static String videoId(String value)throws IOException{
        value=value.trim();
        if(value.matches("[A-Za-z0-9_-]{11}"))return value;
        if(value.length()>512)throw new IOException("Invalid YouTube link");
        try{
            URI u=new URI(value);
            if(!"https".equals(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getPort()!=-1)throw new IOException("Invalid YouTube link");
            String host=u.getHost().toLowerCase(java.util.Locale.ROOT),path=u.getPath(),id=null;
            if("youtu.be".equals(host)&&path.matches("/[A-Za-z0-9_-]{11}/?"))id=path.substring(1,12);
            else if(java.util.Arrays.asList("youtube.com","www.youtube.com","m.youtube.com").contains(host)){
                if("/watch".equals(path)&&u.getRawQuery()!=null){
                    for(String part:u.getRawQuery().split("&"))if(part.startsWith("v=")){if(id!=null)throw new IOException("Duplicate video ID");id=part.substring(2);}
                }else if(path.matches("/(?:shorts|live)/[A-Za-z0-9_-]{11}/?"))id=path.split("/")[2];
            }
            if(id==null||!id.matches("[A-Za-z0-9_-]{11}"))throw new IOException("Invalid YouTube link");
            return id;
        }catch(URISyntaxException e){throw new IOException("Invalid YouTube link",e);}
    }
    static Result parseYoutube(String json,String id)throws Exception{
        JSONObject track=new JSONObject(json).getJSONObject("track"),source=track.getJSONObject("attribution");
        if(!"youtube".equals(source.getString("provider"))||!id.equals(source.getString("id"))||
            !("https://www.youtube.com/watch?v="+id).equals(source.getString("url")))throw new IOException("YouTube attribution mismatch");
        int local=positive(track,"id");Result r=parse(json,1,local);
        return new Result(OK,"Custom ID: "+local+" | "+r.message);
    }
    static Result lookupYoutube(String server,String value){
        if(server.isEmpty())return new Result(UNCONFIGURED,"Set music API in launcher");
        try{
            String id=videoId(value);
            return request(new URL(endpoint(server).toExternalForm()+"?op=youtube&id="+id),json->parseYoutube(json,id));
        }catch(IOException e){return new Result(INVALID,e.getMessage());}
    }
    static Result lookup(String server,int source,int id){
        if(server.isEmpty())return new Result(UNCONFIGURED,"Set music API in launcher");
        try{return request(lookupUrl(endpoint(server),source,id),json->parse(json,source,id));}
        catch(IOException e){return new Result(INVALID,"Invalid API URL or ID");}
    }
    private interface Parser{Result parse(String json)throws Exception;}
    private static Result request(URL url,Parser parser){
        HttpURLConnection c=null;
        try{
            c=(HttpURLConnection)url.openConnection();
            c.setConnectTimeout(6000);c.setReadTimeout(9000);c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setRequestProperty("Accept","application/json");
            int code=c.getResponseCode();
            if(code==404)return new Result(NOT_FOUND,"Song unavailable on server");
            if(code!=200)return new Result(UNAVAILABLE,"API HTTP "+code);
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){MuchoPackage.copy(in,data,65536);}
            try{return parser.parse(new String(data.toByteArray(),StandardCharsets.UTF_8));}
            catch(Exception e){return new Result(INVALID,"Invalid song metadata");}
        }catch(IOException e){return new Result(UNAVAILABLE,"API connection failed");}
        finally{if(c!=null)c.disconnect();}
    }
}
