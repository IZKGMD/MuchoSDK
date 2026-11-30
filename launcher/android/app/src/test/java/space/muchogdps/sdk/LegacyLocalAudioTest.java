package space.muchogdps.sdk;

import org.junit.Test;
import static org.junit.Assert.*;
import java.io.*;

public class LegacyLocalAudioTest {
    @Test public void exactIdAndOfficialPage()throws Exception{
        assertEquals(500476,LegacyLocalAudio.id(" 500476 "));
        assertEquals("https://www.newgrounds.com/audio/listen/500476",LegacyLocalAudio.page(500476));
        for(String v:new String[]{"0","-1","2147483648","1/2","https://example.test","01",""}){
            try{LegacyLocalAudio.id(v);fail(v);}catch(IOException expected){}
        }
    }
    @Test public void boundedCopy()throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        assertEquals(4,LegacyLocalAudio.copy(new ByteArrayInputStream(new byte[]{1,2,3,4}),out,4));
        assertArrayEquals(new byte[]{1,2,3,4},out.toByteArray());
        try{LegacyLocalAudio.copy(new ByteArrayInputStream(new byte[5]),new ByteArrayOutputStream(),4);fail();}catch(IOException expected){}
        try{LegacyLocalAudio.copy(new ByteArrayInputStream(new byte[0]),new ByteArrayOutputStream(),4);fail();}catch(IOException expected){}
    }
}
