package space.muchogdps.sdk;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class LegacyCompatibilityTest {
    @Test public void acceptsStructuralRequirements(){
        assertTrue(LegacyCompatibility.missing(LegacyCompatibility.REQUIRED).isEmpty());
    }
    @Test public void rejectsMissingRender(){
        Set<String> exports=new HashSet<>(LegacyCompatibility.REQUIRED);
        exports.remove("Java_org_cocos2dx_lib_Cocos2dxRenderer_nativeRender");
        assertEquals(1,LegacyCompatibility.missing(exports).size());
    }
    @Test public void fingerprintsAreIdentifiers(){
        assertTrue(LegacyCompatibility.isKnown("1c6d332a877eaafb6cef12eaad41da458b3f98a257f0293f69f7380f0126b95b"));
        assertFalse(LegacyCompatibility.isKnown("unknown"));
        assertTrue(LegacyCompatibility.missing(LegacyCompatibility.REQUIRED).isEmpty());
    }
    @Test public void resolvesFullAndLiteActivities(){
        assertEquals("com.robtopx.geometryjump.GeometryJump", LegacyCompatibility.activityClass("custom.gdps", "1.81", 20));
        assertEquals("com.robtopx.geometryjumplite.GeometryDashLite", LegacyCompatibility.activityClass("com.robtopx.geometryjumplite", "1.81", 21));
        assertNull(LegacyCompatibility.activityClass("custom.gdps", "1.81", 21));
        assertNull(LegacyCompatibility.activityClass("com.robtopx.geometryjumplite", "1.80", 21));
    }
}
