package space.muchogdps.sdk;

import java.io.*;
import java.util.*;
import org.jf.dexlib2.*;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.iface.instruction.*;
import org.jf.dexlib2.iface.reference.MethodReference;
import org.jf.dexlib2.immutable.*;
import org.jf.dexlib2.immutable.reference.ImmutableMethodReference;
import org.jf.dexlib2.builder.MutableMethodImplementation;
import org.jf.dexlib2.builder.instruction.BuilderInstruction35c;
import org.jf.dexlib2.writer.pool.DexPool;
import org.jf.dexlib2.writer.io.MemoryDataStore;

/** Adds a host-Java callback after the original guest JNI render call. */
final class LegacyFramePatch {
    static final String CALLBACK = "Lspace/muchogdps/sdk/LegacyFrameProbe;";
    static final String GUEST_UI = "Lspace/muchogdps/legacy/GuestUi;";
    static byte[] patch(InputStream input) throws IOException { return patch(input,false); }
    static byte[] patch(InputStream input,boolean ui) throws IOException {
        DexBackedDexFile dex = DexBackedDexFile.fromInputStream(DexPatch.OPS, new BufferedInputStream(input));
        DexPool pool = new DexPool(dex.getOpcodes());
        int hooks = 0;
        for (ClassDef c : dex.getClasses()) {
            if (CALLBACK.equals(c.getType()) || GUEST_UI.equals(c.getType())) throw new IOException("Guest defines reserved host callback");
            if (!DexPatch.RENDERER.equals(c.getType())) { pool.internClass(c); continue; }
            List<Method> methods = new ArrayList<>();
            for (Method m : c.getMethods()) {
                if (!"onDrawFrame".equals(m.getName()) || m.getImplementation() == null) { methods.add(m); continue; }
                MutableMethodImplementation impl = new MutableMethodImplementation(m.getImplementation());
                int at = -1;
                List<? extends Instruction> instructions = impl.getInstructions();
                for (int i = 0; i < instructions.size(); i++) {
                    Instruction ins = instructions.get(i);
                    if (!(ins instanceof ReferenceInstruction)) continue;
                    Object ref = ((ReferenceInstruction)ins).getReference();
                    if (!(ref instanceof MethodReference)) continue;
                    MethodReference mr = (MethodReference)ref;
                    if (CALLBACK.equals(mr.getDefiningClass())) throw new IOException("Already instrumented");
                    if (!DexPatch.RENDERER.equals(mr.getDefiningClass()) || !"nativeRender".equals(mr.getName()) ||
                        !mr.getParameterTypes().isEmpty() || !"V".equals(mr.getReturnType())) continue;
                    switch (ins.getOpcode()) {
                        case INVOKE_STATIC: case INVOKE_STATIC_RANGE: case INVOKE_DIRECT: case INVOKE_DIRECT_RANGE:
                        case INVOKE_VIRTUAL: case INVOKE_VIRTUAL_RANGE: break;
                        default: throw new IOException("Unexpected render opcode");
                    }
                    if (at != -1) throw new IOException("Ambiguous render call");
                    at = i;
                }
                if (at < 0) { methods.add(m); continue; }
                impl.addInstruction(at + 1, new BuilderInstruction35c(Opcode.INVOKE_STATIC,0,0,0,0,0,0,
                    new ImmutableMethodReference(CALLBACK,"safeTick",Collections.emptyList(),"V")));
                methods.add(new ImmutableMethod(m.getDefiningClass(),m.getName(),m.getParameters(),m.getReturnType(),
                    m.getAccessFlags(),m.getAnnotations(),m.getHiddenApiRestrictions(),impl));
                hooks++;
            }
            pool.internClass(new ImmutableClassDef(c.getType(),c.getAccessFlags(),c.getSuperclass(),c.getInterfaces(),
                c.getSourceFile(),c.getAnnotations(),c.getFields(),methods));
        }
        if (hooks != 1) throw new IOException("Expected exactly one render hook, found " + hooks);
        if(ui) {
            Method tick=new ImmutableMethod(GUEST_UI,"tick",Collections.emptyList(),"I",
                0x109,Collections.emptySet(),Collections.emptySet(),null);
            pool.internClass(new ImmutableClassDef(GUEST_UI,0x11,"Ljava/lang/Object;",Collections.emptyList(),
                null,Collections.emptySet(),Collections.emptyList(),Arrays.asList(tick,
                    new ImmutableMethod(GUEST_UI,"registerMod",Collections.singletonList(
                        new ImmutableMethodParameter("Ljava/lang/String;",Collections.emptySet(),null)),"I",0x109,Collections.emptySet(),Collections.emptySet(),null),
                    new ImmutableMethod(GUEST_UI,"tickMods",Collections.emptyList(),"I",0x109,Collections.emptySet(),Collections.emptySet(),null),
                    new ImmutableMethod(GUEST_UI,"pollSong",Collections.emptyList(),"Ljava/lang/String;",0x109,Collections.emptySet(),Collections.emptySet(),null),
                    new ImmutableMethod(GUEST_UI,"songResult",Arrays.asList(
                        new ImmutableMethodParameter("I",Collections.emptySet(),null),
                        new ImmutableMethodParameter("I",Collections.emptySet(),null),
                        new ImmutableMethodParameter("I",Collections.emptySet(),null),
                        new ImmutableMethodParameter("Ljava/lang/String;",Collections.emptySet(),null)),"V",0x109,Collections.emptySet(),Collections.emptySet(),null))));
        }
        MemoryDataStore out = new MemoryDataStore();
        pool.writeTo(out);
        return out.getData();
    }
}
