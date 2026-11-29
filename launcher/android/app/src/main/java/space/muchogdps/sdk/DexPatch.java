package space.muchogdps.sdk;

import java.io.*;
import java.util.*;
import org.jf.dexlib2.*;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.iface.instruction.Instruction;
import org.jf.dexlib2.iface.instruction.ReferenceInstruction;
import org.jf.dexlib2.iface.reference.MethodReference;
import org.jf.dexlib2.immutable.*;
import org.jf.dexlib2.immutable.reference.ImmutableMethodReference;
import org.jf.dexlib2.builder.MutableMethodImplementation;
import org.jf.dexlib2.builder.instruction.BuilderInstruction35c;
import org.jf.dexlib2.builder.instruction.BuilderInstruction3rc;
import org.jf.dexlib2.iface.instruction.formats.Instruction35c;
import org.jf.dexlib2.iface.instruction.formats.Instruction3rc;
import org.jf.dexlib2.writer.pool.DexPool;
import org.jf.dexlib2.writer.io.MemoryDataStore;

final class DexPatch {
    static final String RENDERER="Lorg/cocos2dx/lib/Cocos2dxRenderer;";
    static final String PROBE="Lspace/muchogdps/bootstrap/FrameProbe;";
    static final Opcodes OPS=Opcodes.forApi(23);
    private static boolean call(Instruction ins,String owner,String name){
        if(!(ins instanceof ReferenceInstruction))return false;
        switch(ins.getOpcode()){
            case INVOKE_STATIC: case INVOKE_STATIC_RANGE: case INVOKE_VIRTUAL: case INVOKE_VIRTUAL_RANGE: case INVOKE_DIRECT: case INVOKE_DIRECT_RANGE: break;
            default:return false;
        }
        Object ref=((ReferenceInstruction)ins).getReference();
        if(!(ref instanceof MethodReference))return false;
        MethodReference m=(MethodReference)ref;
        return owner.equals(m.getDefiningClass())&&name.equals(m.getName())&&m.getParameterTypes().isEmpty()&&"V".equals(m.getReturnType());
    }
    static byte[] patch(InputStream original,InputStream helper)throws IOException{return patch(original,helper,false);}
    static byte[] patch(InputStream original,InputStream helper,boolean hosted)throws IOException{
        DexBackedDexFile game=DexBackedDexFile.fromInputStream(OPS,new BufferedInputStream(original));
        DexBackedDexFile bootstrap=DexBackedDexFile.fromInputStream(OPS,new BufferedInputStream(helper));
        DexPool pool=new DexPool(game.getOpcodes());
        int hooks=0,helpers=0,paths=0;
        for(ClassDef c:game.getClasses()){
            if(c.getType().equals(PROBE))throw new IOException("Already patched");
            boolean pathClass=hosted&&c.getType().equals("Lorg/cocos2dx/lib/Cocos2dxHelper;");
            if(!c.getType().equals(RENDERER)&&!pathClass){pool.internClass(c);continue;}
            List<Method> methods=new ArrayList<>();
            for(Method m:c.getMethods()){
                if(!(pathClass?m.getName().equals("init"):m.getName().equals("onDrawFrame"))||m.getImplementation()==null){methods.add(m);continue;}
                MutableMethodImplementation impl=new MutableMethodImplementation(m.getImplementation());
                List<? extends Instruction> list=impl.getInstructions();
                if(pathClass){
                    for(int j=0;j<list.size();j++){
                        Instruction ins=list.get(j);if(!(ins instanceof ReferenceInstruction))continue;
                        Object ref=((ReferenceInstruction)ins).getReference();if(!(ref instanceof MethodReference))continue;
                        MethodReference mr=(MethodReference)ref;
                        if(!mr.getDefiningClass().equals(c.getType())||!mr.getName().equals("nativeSetApkPath")||!mr.getParameterTypes().toString().equals("[Ljava/lang/String;]")||!mr.getReturnType().equals("V"))continue;
                        ImmutableMethodReference replacement=new ImmutableMethodReference(PROBE,"setApkPath",Collections.singletonList("Ljava/lang/String;"),"V");
                        if(ins.getOpcode()==Opcode.INVOKE_STATIC&&ins instanceof Instruction35c){Instruction35c v=(Instruction35c)ins;impl.replaceInstruction(j,new BuilderInstruction35c(Opcode.INVOKE_STATIC,v.getRegisterCount(),v.getRegisterC(),v.getRegisterD(),v.getRegisterE(),v.getRegisterF(),v.getRegisterG(),replacement));}
                        else if(ins.getOpcode()==Opcode.INVOKE_STATIC_RANGE&&ins instanceof Instruction3rc){Instruction3rc v=(Instruction3rc)ins;impl.replaceInstruction(j,new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE,v.getStartRegister(),v.getRegisterCount(),replacement));}
                        else throw new IOException("Unexpected APK path call");
                        paths++;
                    }
                    methods.add(new ImmutableMethod(m.getDefiningClass(),m.getName(),m.getParameters(),m.getReturnType(),m.getAccessFlags(),m.getAnnotations(),m.getHiddenApiRestrictions(),impl));continue;
                }
                int at=-1;
                for(int i=0;i<list.size();i++){
                    if(call(list.get(i),PROBE,"safeTick"))throw new IOException("Already patched");
                    if(call(list.get(i),RENDERER,"nativeRender")){if(at!=-1)throw new IOException("Ambiguous nativeRender calls");at=i;}
                }
                if(at<0){methods.add(m);continue;}
                impl.addInstruction(at+1,new BuilderInstruction35c(Opcode.INVOKE_STATIC,0,0,0,0,0,0,
                    new ImmutableMethodReference(PROBE,"safeTick",Collections.emptyList(),"V")));
                methods.add(new ImmutableMethod(m.getDefiningClass(),m.getName(),m.getParameters(),m.getReturnType(),
                    m.getAccessFlags(),m.getAnnotations(),m.getHiddenApiRestrictions(),impl));
                hooks++;
            }
            pool.internClass(new ImmutableClassDef(c.getType(),c.getAccessFlags(),c.getSuperclass(),c.getInterfaces(),c.getSourceFile(),c.getAnnotations(),c.getFields(),methods));
        }
        if(hooks!=1)throw new IOException("Expected exactly one legacy frame callback; found "+hooks);
        if(hosted&&paths!=1)throw new IOException("Expected exactly one legacy APK path callback; found "+paths);
        for(ClassDef c:bootstrap.getClasses()){
            if(!c.getType().equals(PROBE))throw new IOException("Unexpected helper class");
            pool.internClass(c);helpers++;
        }
        if(helpers!=1)throw new IOException("Missing frame probe helper");
        MemoryDataStore out=new MemoryDataStore();
        pool.writeTo(out);
        return out.getData();
    }
}
