package space.muchogdps.sdk;
import java.io.*;
import java.util.*;
import org.jf.dexlib2.*;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.iface.*;
import org.jf.dexlib2.iface.instruction.*;
import org.jf.dexlib2.iface.instruction.formats.*;
import org.jf.dexlib2.iface.reference.MethodReference;
import org.jf.dexlib2.immutable.*;
import org.jf.dexlib2.immutable.reference.ImmutableMethodReference;
import org.jf.dexlib2.builder.MutableMethodImplementation;
import org.jf.dexlib2.builder.instruction.*;
import org.jf.dexlib2.writer.pool.DexPool;
import org.jf.dexlib2.writer.io.MemoryDataStore;

final class ModernDexPatch {
    static final String GAME="Lcom/robtopx/geometryjump/GeometryJump;";
    static final String HELPER="Lorg/cocos2dx/lib/Cocos2dxHelper;";
    static final String RENDER="Lorg/cocos2dx/lib/Cocos2dxRenderer;";
    static final String BRIDGE="Lspace/muchogdps/modern/ModernBridge;";
    static final Opcodes OPS=Opcodes.forApi(35);
    private static boolean match(Instruction i,String owner,String name,String args){
        if(!(i instanceof ReferenceInstruction))return false;
        Object ref=((ReferenceInstruction)i).getReference();if(!(ref instanceof MethodReference))return false;
        MethodReference r=(MethodReference)ref;
        return r.getDefiningClass().equals(owner)&&r.getName().equals(name)&&r.getParameterTypes().toString().equals(args)&&r.getReturnType().equals("V");
    }
    static byte[] patch(InputStream source,InputStream bridge)throws IOException{
        DexBackedDexFile game=DexBackedDexFile.fromInputStream(OPS,new BufferedInputStream(source));
        DexBackedDexFile extra=DexBackedDexFile.fromInputStream(OPS,new BufferedInputStream(bridge));
        DexPool pool=new DexPool(game.getOpcodes());int mounted=0,paths=0,frames=0,added=0;
        for(ClassDef c:game.getClasses()){
            String type=c.getType();if(type.equals(BRIDGE))throw new IOException("Already patched");
            if(!type.equals(GAME)&&!type.equals(HELPER)&&!type.equals(RENDER)){pool.internClass(c);continue;}
            List<Method> methods=new ArrayList<>();
            for(Method m:c.getMethods()){
                MethodImplementation old=m.getImplementation();
                if(old==null){methods.add(m);continue;}
                boolean mount=type.equals(GAME)&&m.getName().equals("onCreate")&&m.getParameterTypes().toString().equals("[Landroid/os/Bundle;]");
                boolean path=type.equals(HELPER)&&m.getName().equals("init");
                boolean frame=type.equals(RENDER)&&m.getName().equals("onDrawFrame");
                if(!mount&&!path&&!frame){methods.add(m);continue;}
                MutableMethodImplementation impl=new MutableMethodImplementation(old);
                if(mount){
                    if((m.getAccessFlags()&8)!=0||impl.getRegisterCount()<2)throw new IOException("Unexpected Activity register layout");
                    int receiver=impl.getRegisterCount()-2;
                    impl.addInstruction(0,new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE,receiver,1,
                        new ImmutableMethodReference(BRIDGE,"mount",Collections.singletonList("Landroid/app/Activity;"),"V")));
                    mounted++;
                }else{
                    List<? extends Instruction> ins=impl.getInstructions();
                    int index=-1;
                    for(int i=0;i<ins.size();i++){
                        boolean hit=path?match(ins.get(i),HELPER,"nativeSetApkPath","[Ljava/lang/String;]"):match(ins.get(i),RENDER,"nativeRender","[]");
                        if(hit){if(index!=-1)throw new IOException("Ambiguous native call");index=i;}
                    }
                    if(index<0)throw new IOException("Missing native call in "+m.getName());
                    if(path){
                        Instruction v=ins.get(index);ImmutableMethodReference r=new ImmutableMethodReference(BRIDGE,"setApkPath",Collections.singletonList("Ljava/lang/String;"),"V");
                        if(v.getOpcode()==Opcode.INVOKE_STATIC&&v instanceof Instruction35c){
                            Instruction35c a=(Instruction35c)v;
                            impl.replaceInstruction(index,new BuilderInstruction35c(Opcode.INVOKE_STATIC,a.getRegisterCount(),a.getRegisterC(),a.getRegisterD(),a.getRegisterE(),a.getRegisterF(),a.getRegisterG(),r));
                        }else if(v.getOpcode()==Opcode.INVOKE_STATIC_RANGE&&v instanceof Instruction3rc){
                            Instruction3rc a=(Instruction3rc)v;impl.replaceInstruction(index,new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE,a.getStartRegister(),a.getRegisterCount(),r));
                        }else throw new IOException("Unsupported APK path invoke");
                        paths++;
                    }else{
                        impl.addInstruction(index+1,new BuilderInstruction35c(Opcode.INVOKE_STATIC,0,0,0,0,0,0,
                            new ImmutableMethodReference(BRIDGE,"tick",Collections.emptyList(),"V")));frames++;
                    }
                }
                methods.add(new ImmutableMethod(m.getDefiningClass(),m.getName(),m.getParameters(),m.getReturnType(),m.getAccessFlags(),m.getAnnotations(),m.getHiddenApiRestrictions(),impl));
            }
            pool.internClass(new ImmutableClassDef(c.getType(),c.getAccessFlags(),c.getSuperclass(),c.getInterfaces(),c.getSourceFile(),c.getAnnotations(),c.getFields(),methods));
        }
        for(ClassDef c:extra.getClasses()){if(!BRIDGE.equals(c.getType()))throw new IOException("Unexpected bridge class");pool.internClass(c);added++;}
        if(mounted!=1||paths!=1||frames!=1||added!=1)throw new IOException("Patch counts: "+mounted+"/"+paths+"/"+frames+"/"+added);
        MemoryDataStore store=new MemoryDataStore();pool.writeTo(store);return store.getData();
    }
}
