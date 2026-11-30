package space.muchogdps.sdk;
import java.io.*;
import org.junit.Test;
import static org.junit.Assert.*;
import org.jf.dexlib2.Opcode;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.iface.instruction.*;
import org.jf.dexlib2.iface.reference.MethodReference;
public class LegacyFramePatchTest {
    @Test public void keepsOriginalCallAndAppendsHostCallback() throws Exception {
        byte[] out = LegacyFramePatch.patch(new ByteArrayInputStream(DexPatchTest.fixture(DexPatch.RENDERER,true)));
        DexBackedDexFile dex = DexBackedDexFile.fromInputStream(DexPatch.OPS,new ByteArrayInputStream(out));
        assertEquals(1,dex.getClasses().size());
        ClassDef c = dex.getClasses().iterator().next();
        Method m = c.getMethods().iterator().next();
        java.util.Iterator<? extends Instruction> ins = m.getImplementation().getInstructions().iterator();
        MethodReference render = (MethodReference)((ReferenceInstruction)ins.next()).getReference();
        assertEquals("nativeRender",render.getName());
        MethodReference callback = (MethodReference)((ReferenceInstruction)ins.next()).getReference();
        assertEquals(LegacyFramePatch.CALLBACK,callback.getDefiningClass());
        assertEquals("safeTick",callback.getName());
        assertEquals(Opcode.RETURN_VOID,ins.next().getOpcode());
        assertFalse(ins.hasNext());
    }
    @Test public void addsGuestNativeBridgeOnlyForUi() throws Exception {
        byte[] out=LegacyFramePatch.patch(new ByteArrayInputStream(DexPatchTest.fixture(DexPatch.RENDERER,true)),true);
        DexBackedDexFile dex=DexBackedDexFile.fromInputStream(DexPatch.OPS,new ByteArrayInputStream(out));
        assertEquals(2,dex.getClasses().size());
        boolean found=false;
        for(ClassDef c:dex.getClasses())if(LegacyFramePatch.GUEST_UI.equals(c.getType())){
            java.util.Set<String> names=new java.util.HashSet<>();
            for(Method m:c.getMethods()){names.add(m.getName());assertEquals(m.getName().equals("pollSong")?"Ljava/lang/String;":m.getName().equals("songResult")?"V":"I",m.getReturnType());assertEquals(0x109,m.getAccessFlags());assertNull(m.getImplementation());}
            assertEquals(new java.util.HashSet<>(java.util.Arrays.asList("tick","registerMod","tickMods","pollSong","songResult")),names);found=true;
        }
        assertTrue(found);
    }
    @Test(expected=IOException.class) public void rejectsUnknownRenderer() throws Exception {
        LegacyFramePatch.patch(new ByteArrayInputStream(DexPatchTest.fixture("Ltest/Unknown;",true)));
    }
    @Test(expected=IOException.class) public void rejectsDoublePatch() throws Exception {
        byte[] first = LegacyFramePatch.patch(new ByteArrayInputStream(DexPatchTest.fixture(DexPatch.RENDERER,true)));
        LegacyFramePatch.patch(new ByteArrayInputStream(first));
    }
    @Test(expected=IOException.class) public void rejectsReservedClass() throws Exception {
        LegacyFramePatch.patch(new ByteArrayInputStream(DexPatchTest.fixture(LegacyFramePatch.CALLBACK,false)));
    }
}
