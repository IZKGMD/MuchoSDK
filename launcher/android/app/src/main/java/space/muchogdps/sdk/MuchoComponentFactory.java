package space.muchogdps.sdk;
import android.app.Activity;
import android.app.AppComponentFactory;
import android.content.Intent;
import android.os.Build;

public final class MuchoComponentFactory extends AppComponentFactory {
    @Override public Activity instantiateActivity(ClassLoader cl,String name,Intent intent)
        throws InstantiationException,IllegalAccessException,ClassNotFoundException {
        if(Build.VERSION.SDK_INT>=30 && ModernGameActivity.class.getName().equals(name)){
            ClassLoader game=ModernHostEntry.gameLoader;
            if(game==null)throw new InstantiationException("Modern host has not prepared a game classloader");
            ModernHostEntry.record("FACTORY: creating installed game Activity");
            try{return super.instantiateActivity(game,"com.robtopx.geometryjump.GeometryJump",intent);}
            catch(InstantiationException | IllegalAccessException | ClassNotFoundException | LinkageError e){
                ModernHostEntry.record("FACTORY_FAILED: "+e);
                intent.putExtra("hostError",e.toString());
                return super.instantiateActivity(cl,name,intent);
            }
        }
        return super.instantiateActivity(cl,name,intent);
    }
}
