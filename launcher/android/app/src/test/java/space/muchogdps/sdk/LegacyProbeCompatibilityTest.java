package space.muchogdps.sdk;
import org.junit.Test;
import static org.junit.Assert.*;
public class LegacyProbeCompatibilityTest {
    private static final String BUILD20="1be5bda845ee019844cc9c2994204f103d89d5106c04532faef38157e2033739";
    @Test public void supportsBothInspectedArmv7Builds(){
        assertTrue(LegacyProbeCompatibility.supports("1.81",20,"armeabi-v7a",BUILD20));
        assertTrue(LegacyProbeCompatibility.supports("1.81",20,"armeabi-v7a","cfb51b140a65bedba0cb95de1b8255561aa9c7cdca9101f93ac253aa64b74540"));
    }
    @Test public void rejectsUnknownEngineAndWrongAbiOrVersion(){
        assertFalse(LegacyProbeCompatibility.supports("1.81",20,"armeabi-v7a","0000000000000000000000000000000000000000000000000000000000000000"));
        assertFalse(LegacyProbeCompatibility.supports("1.81",20,"armeabi",BUILD20));
        assertFalse(LegacyProbeCompatibility.supports("1.81",20,"arm64-v8a",BUILD20));
        assertFalse(LegacyProbeCompatibility.supports("1.80",20,"armeabi-v7a",BUILD20));
        assertFalse(LegacyProbeCompatibility.supports("1.81",19,"armeabi-v7a",BUILD20));
        assertFalse(LegacyProbeCompatibility.supports("1.81",20,"armeabi-v7a",null));
    }
}
