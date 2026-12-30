package nova.app;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;

public class Main extends Activity {
  public void onCreate(Bundle b) {
    super.onCreate(b);
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL);
    l.addView(new Orb(this), -1, 700);
    Button on = new Button(this); on.setText("Activar Nova");
    Button off = new Button(this); off.setText("Apagar Nova");
    l.addView(on); l.addView(off);
    setContentView(l);
    requestPermissions(new String[]{"android.permission.RECORD_AUDIO", "android.permission.READ_CONTACTS",
      "android.permission.CALL_PHONE", "android.permission.SEND_SMS"}, 1);
    on.setOnClickListener(v -> {
      if (!Settings.canDrawOverlays(this))
        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
      else if (checkSelfPermission("android.permission.RECORD_AUDIO") != 0)
        Toast.makeText(this, "Falta el permiso del micrófono", Toast.LENGTH_LONG).show();
      else startForegroundService(new Intent(this, Nova.class));
    });
    off.setOnClickListener(v -> stopService(new Intent(this, Nova.class)));
  }
}
