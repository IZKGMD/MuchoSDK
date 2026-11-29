package space.muchogdps.sdk;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.io.*;
import org.jf.dexlib2.*;
import org.jf.dexlib2.iface.ClassDef;
import org.jf.dexlib2.immutable.*;
import org.jf.dexlib2.immutable.instruction.*;
import org.jf.dexlib2.immutable.reference.ImmutableMethodReference;
import org.jf.dexlib2.writer.pool.DexPool;
import org.jf.dexlib2.writer.io.MemoryDataStore;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
public class DexPatchTest {
    static byte[] fixture(String owner,boolean renderer)throws Exception {
        DexPool pool=new DexPool(DexPatch.OPS);
        ImmutableMethodImplementation impl=new ImmutableMethodImplementation(1,
            renderer?Arrays.asList(new ImmutableInstruction35c(Opcode.INVOKE_STATIC,0,0,0,0,0,0,new ImmutableMethodReference(owner,"nativeRender",Collections.emptyList(),"V")),new ImmutableInstruction10x(Opcode.RETURN_VOID)):
                Collections.singletonList(new ImmutableInstruction10x(Opcode.RETURN_VOID)),Collections.emptyList(),Collections.emptyList());
        ImmutableMethod method=new ImmutableMethod(owner,renderer?"onDrawFrame":"safeTick",Collections.emptyList(),"V",9,Collections.emptySet(),Collections.emptySet(),impl);
        pool.internClass(new ImmutableClassDef(owner,1,"Ljava/lang/Object;",Collections.emptyList(),null,Collections.emptyList(),Collections.emptyList(),Collections.singletonList(method)));
        MemoryDataStore store=new MemoryDataStore();pool.writeTo(store);return store.getData();
    }
    @Test public void patchesExactlyOneRenderer()throws Exception{
        byte[] out=DexPatch.patch(new ByteArrayInputStream(fixture(DexPatch.RENDERER,true)),new ByteArrayInputStream(fixture(DexPatch.PROBE,false)));
        DexBackedDexFile result=DexBackedDexFile.fromInputStream(DexPatch.OPS,new ByteArrayInputStream(out));
        assertEquals(2,result.getClasses().size());
        for(ClassDef c:result.getClasses())if(c.getType().equals(DexPatch.RENDERER)){
            int count=0;for(org.jf.dexlib2.iface.Method m:c.getMethods())for(org.jf.dexlib2.iface.instruction.Instruction i:m.getImplementation().getInstructions())count++;
            assertEquals(3,count);
        }
    }
    @Test(expected=IOException.class) public void rejectsUnknownRenderer()throws Exception{
        DexPatch.patch(new ByteArrayInputStream(fixture("Ltest/Unknown;",true)),new ByteArrayInputStream(fixture(DexPatch.PROBE,false)));
    }
}
