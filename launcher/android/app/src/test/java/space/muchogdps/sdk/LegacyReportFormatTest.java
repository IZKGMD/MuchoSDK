package space.muchogdps.sdk;
import org.junit.Test;
import static org.junit.Assert.*;
public class LegacyReportFormatTest {
    @Test public void readsOnlyCurrentStatus(){
        assertEquals("NO_REPORT",LegacyReportFormat.status(""));
        assertEquals("NO_REPORT",LegacyReportFormat.status("Status: GUEST_CODE_CONFIRMED"));
        assertEquals("LOAD_RETURNED_UNVERIFIED",LegacyReportFormat.status("Status: LOAD_RETURNED_UNVERIFIED\nold GUEST_CODE_CONFIRMED"));
    }
    @Test public void verifiesExactSessionAndReturnValue(){
        String p="/private/session-2/libmucho_legacy_smoke.so";
        assertTrue(LegacyReportFormat.hasSmokeProof("I Armbat JNI_OnLoad: "+p+"=0x00010006\n",p));
        assertFalse(LegacyReportFormat.hasSmokeProof("I Armbat JNI_OnLoad: /private/session-1/libmucho_legacy_smoke.so=0x00010006\n",p));
        assertFalse(LegacyReportFormat.hasSmokeProof("I Armbat JNI_OnLoad: "+p+"=0x00010004",p));
        assertFalse(LegacyReportFormat.hasSmokeProof("I Armbat JNI_OnLoad: "+p+"=0x00010006oops",p));
        assertFalse(LegacyReportFormat.hasSmokeProof("GUEST_SMOKE_LOAD_RETURNED",p));
    }
    @Test public void sanitizesMultilineDetail(){
        assertEquals("a b c",LegacyReportFormat.singleLine("a\nb\rc"));
    }
}
