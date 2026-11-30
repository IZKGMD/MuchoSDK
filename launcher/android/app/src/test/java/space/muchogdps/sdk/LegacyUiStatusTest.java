package space.muchogdps.sdk;
import org.junit.Test;
import static org.junit.Assert.*;
public class LegacyUiStatusTest {
    @Test public void mapsHandleAndSymbolErrors(){
        assertTrue(LegacyUiStatus.describe(-100).contains("RTLD_NOLOAD"));
        assertTrue(LegacyUiStatus.describe(-101).contains("sharedDirector"));
        assertTrue(LegacyUiStatus.describe(-120).contains("_ZTVN7cocos2d6CCMenuE"));
        assertEquals("Native UI status -999",LegacyUiStatus.describe(-999));
    }
}
