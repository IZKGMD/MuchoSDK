package space.muchogdps.sdk;
import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
/** Fallback when the private legacy host cannot instantiate the game. */
public final class HostedGameActivity extends Activity {
    @Override public void onCreate(Bundle b){super.onCreate(b);TextView t=new TextView(this);t.setText("Game host failed: "+getIntent().getStringExtra("hostError"));setContentView(t);}
}
