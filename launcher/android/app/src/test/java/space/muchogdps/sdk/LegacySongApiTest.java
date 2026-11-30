package space.muchogdps.sdk;
import org.junit.Test;
import static org.junit.Assert.*;
public class LegacySongApiTest {
    private static String data(String source){
        return "{\"version\":1,\"track\":{\"id\":42,\"title\":\"Test Song\",\"artist\":\"Artist\",\"bytes\":1024,\"url\":\"/music/test.mp3\",\"sha256\":\"0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef\",\"source\":"+source+"}}";
    }
    @Test public void separateNamespaces()throws Exception{
        assertEquals("https://example.org/api/v2/music-library.php?op=newgrounds&id=42",LegacySongApi.lookupUrl(LegacySongApi.endpoint("https://example.org/api/v2/music-library.php"),0,42).toString());
        assertEquals("https://example.org/api/v2/music-library.php?op=muchocore&id=42",LegacySongApi.lookupUrl(LegacySongApi.endpoint("https://example.org/api/v2/music-library.php"),1,42).toString());
        assertEquals("Test Song / Artist",LegacySongApi.parse(data("null"),1,42).message);
        assertEquals(0,LegacySongApi.parse(data("{\"provider\":\"newgrounds\",\"id\":123}"),0,123).status);
    }
    @Test public void youtubeLookup()throws Exception{
        String id="AbCdEf123_4";
        assertEquals(id,LegacySongApi.videoId("https://youtu.be/"+id+"?si=example"));
        assertEquals(id,LegacySongApi.videoId("https://www.youtube.com/watch?v="+id));
        String json=data("null").replace("\"source\":null","\"source\":null,\"attribution\":{\"provider\":\"youtube\",\"id\":\""+id+"\",\"url\":\"https://www.youtube.com/watch?v="+id+"\"}");
        assertTrue(LegacySongApi.parseYoutube(json,id).message.startsWith("Custom ID: 42"));
    }
    @Test(expected=java.io.IOException.class) public void rejectYoutubeImpersonation()throws Exception{LegacySongApi.videoId("https://youtube.com.example/watch?v=AbCdEf123_4");}
    @Test(expected=java.io.IOException.class) public void rejectCrossSource()throws Exception{LegacySongApi.parse(data("{\"provider\":\"newgrounds\",\"id\":42}"),1,42);}
    @Test(expected=java.io.IOException.class) public void rejectWrongId()throws Exception{LegacySongApi.parse(data("{\"provider\":\"newgrounds\",\"id\":123}"),0,42);}
    @Test(expected=java.io.IOException.class) public void rejectCleartext()throws Exception{LegacySongApi.endpoint("http://example.org/api/v2/music-library.php");}
    @Test(expected=java.io.IOException.class) public void rejectBadPath()throws Exception{LegacySongApi.parse(data("null").replace("/music/test.mp3","https://evil.example/test.mp3"),1,42);}
}
