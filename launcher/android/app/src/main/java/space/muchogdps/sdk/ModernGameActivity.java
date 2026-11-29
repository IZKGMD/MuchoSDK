package space.muchogdps.sdk;
import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
public final class ModernGameActivity extends Activity {
    @Override public void onCreate(Bundle b){
        super.onCreate(b);TextView t=new TextView(this);
        t.setText("Game creation failed: "+getIntent().getStringExtra("hostError"));setContentView(t);
    }
}
