package nova.app;
import android.app.*;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.graphics.PixelFormat;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.AlarmClock;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.speech.tts.*;
import android.telephony.SmsManager;
import android.view.*;
import android.widget.Toast;
import java.text.Normalizer;
import java.util.*;
import org.json.JSONObject;
import org.vosk.*;
import org.vosk.android.*;

public class Nova extends Service implements RecognitionListener {
  private SpeechService oido;
  private TextToSpeech voz;
  private Orb orb;
  private final Handler h = new Handler(Looper.getMainLooper());
  private long atento;
  private String smsNumero, smsTexto;
  private final Runnable ocultar = () -> { orb.setVisibility(View.GONE); orb.activo = false; smsNumero = null; };

  public IBinder onBind(Intent i) { return null; }

  public void onCreate() {
    super.onCreate();
    getSystemService(NotificationManager.class).createNotificationChannel(
      new NotificationChannel("n", "Nova", NotificationManager.IMPORTANCE_LOW));
    startForeground(1, new Notification.Builder(this, "n").setContentTitle("Nova está escuchando")
      .setSmallIcon(android.R.drawable.ic_btn_speak_now).build());
    orb = new Orb(this);
    orb.setVisibility(View.GONE);
    WindowManager.LayoutParams lp = new WindowManager.LayoutParams(360, 360,
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT);
    lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
    getSystemService(WindowManager.class).addView(orb, lp);
    voz = new TextToSpeech(this, s -> {
      voz.setLanguage(new Locale("es", "ES"));
      voz.setOnUtteranceProgressListener(new UtteranceProgressListener() {
        public void onStart(String id) { pausa(true); }
        public void onDone(String id) { pausa(false); }
        public void onError(String id) { pausa(false); }
      });
    });
    StorageService.unpack(this, "model", "model", m -> {
      try {
        oido = new SpeechService(new Recognizer(m, 16000f), 16000f);
        oido.startListening(this);
        Toast.makeText(this, "Nova lista", Toast.LENGTH_SHORT).show();
      } catch (Exception e) { onError(e); }
    }, this::onError);
  }

  private void pausa(boolean p) { if (oido != null) oido.setPause(p); }

  public void onDestroy() {
    if (oido != null) { oido.stop(); oido.shutdown(); }
    voz.shutdown();
    h.removeCallbacksAndMessages(null);
    getSystemService(WindowManager.class).removeView(orb);
  }

  static String limpiar(String s) {
    return Normalizer.normalize(s.toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim();
  }
  private void mostrar() {
    orb.activo = true; orb.setVisibility(View.VISIBLE);
    h.removeCallbacks(ocultar); h.postDelayed(ocultar, 9000);
  }
  private void decir(String... o) {
    voz.speak(o[new Random().nextInt(o.length)], TextToSpeech.QUEUE_FLUSH, null, "v");
  }
  private static boolean hay(String t, String re) { return t.matches(".*\\b(" + re + ")\\b.*"); }

  public void onPartialResult(String j) { if (hay(limpiar(j), "nova|noba")) mostrar(); }
  public void onFinalResult(String j) { }
  public void onTimeout() { }
  public void onError(Exception e) { Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show(); }

  public void onResult(String j) {
    try {
      String t = limpiar(new JSONObject(j).optString("text"));
      if (t.isEmpty()) return;
      boolean llamado = hay(t, "nova|noba");
      if (!llamado && System.currentTimeMillis() > atento) return;
      t = t.replaceFirst("^.*?\\b(nova|noba)\\b ?", "").replaceFirst("^((oye|por favor|puedes|podrias|quiero que|me)( |$))+", "").replaceFirst(" ?por favor$", "").trim();
      mostrar();
      atento = System.currentTimeMillis() + 8000;
      if (t.isEmpty()) decir("A sus órdenes, amo", "Dígame, amo", "Le escucho");
      else { atento = 0; orden(t); }
    } catch (Exception e) { decir("No pude hacerlo"); }
  }

  private void abrir(Intent i) { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }

  private void orden(String t) throws Exception {
    if (smsNumero != null) {
      if (t.equals("si") || hay(t, "envialo|confirmo|manda")) {
        SmsManager.getDefault().sendTextMessage(smsNumero, null, smsTexto, null, null);
        decir("Mensaje enviado", "Listo, enviado");
      } else decir("Mensaje cancelado");
      smsNumero = null;
    } else if (t.matches("(manda|mandale|envia|enviale|escribe|escribele)\\b.+ a .+ (que diga|diciendo) .+")) {
      String[] p = t.split(" (que diga|diciendo) ", 2);
      String quien = p[0].substring(p[0].lastIndexOf(" a ") + 3), n = numero(quien);
      if (n == null) decir("No encontré ese contacto");
      else if (p[0].contains("whatsapp") || p[0].contains("guasap")) {
        n = n.replaceAll("\\D", "");
        if (n.length() == 8) n = "53" + n;
        abrir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + n + "?text=" + Uri.encode(p[1]))));
        decir("Toque enviar para confirmar");
      } else {
        smsNumero = n; smsTexto = p[1]; atento = System.currentTimeMillis() + 15000; h.removeCallbacks(ocultar); h.postDelayed(ocultar, 15000);
        decir("Para " + quien + ": " + p[1] + ". ¿Lo envío?");
      }
    } else if (hay(t, "hora")) decir("Son las " + new java.text.SimpleDateFormat("h:mm a", new Locale("es")).format(new Date()));
    else if (hay(t, "fecha|que dia")) decir("Hoy es " + new java.text.SimpleDateFormat("EEEE d 'de' MMMM", new Locale("es")).format(new Date()));
    else if (hay(t, "bateria|carga")) decir("Tiene " + getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + " por ciento de batería");
    else if (hay(t, "linterna|luz")) {
      boolean on = !hay(t, "apaga|apagar|quita");
      CameraManager c = getSystemService(CameraManager.class);
      c.setTorchMode(c.getCameraIdList()[0], on);
      decir(on ? "Luz encendida" : "Luz apagada", "Hecho");
    } else if (hay(t, "volumen")) {
      getSystemService(AudioManager.class).adjustStreamVolume(AudioManager.STREAM_MUSIC,
        hay(t, "baja|bajar|menos") ? AudioManager.ADJUST_LOWER : AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
      decir("Hecho", "Listo");
    } else if (t.matches("(llama|llamar|marca|telefonea)( a)? .+")) {
      String n = numero(t.replaceFirst("\\S+( a)? ", ""));
      if (n == null) decir("No encontré ese contacto");
      else { decir("Llamando"); abrir(new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(n)))); }
    } else if (hay(t, "alarma|despiertame")) {
      String[] u = "cero una dos tres cuatro cinco seis siete ocho nueve diez once doce trece catorce quince dieciseis diecisiete dieciocho diecinueve veinte veintiuna veintidos veintitres".split(" ");
      int hora = -1;
      for (String w : t.split(" ")) { int i = Arrays.asList(u).indexOf(w); if (i > 0) { hora = i; break; } }
      if (hora < 0) { decir("Diga, por ejemplo: Nova, alarma a las siete"); return; }
      if (hay(t, "tarde|noche") && hora < 12) hora += 12;
      int min = hay(t, "y media") ? 30 : hay(t, "y cuarto") ? 15 : 0;
      abrir(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, hora)
        .putExtra(AlarmClock.EXTRA_MINUTES, min).putExtra(AlarmClock.EXTRA_SKIP_UI, true));
      decir("Alarma puesta", "Le despertaré");
    } else if (t.matches("(abre|abrir|abreme|inicia|pon|entra en|entra a) .+")) {
      String q = t.replaceFirst("(entra (en|a)|\\S+) (la |el )?(aplicacion )?", "").replace("guasap", "whatsapp").replace(" ", "");
      for (ResolveInfo r : getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
        if (limpiar(r.loadLabel(getPackageManager()).toString()).replace(" ", "").contains(q)) {
          decir("Abriendo", "Enseguida", "Hecho");
          abrir(getPackageManager().getLaunchIntentForPackage(r.activityInfo.packageName));
          return;
        }
      }
      decir("No encontré esa aplicación");
    } else if (t.matches("(busca|buscar|investiga) .+")) {
      abrir(new Intent(Intent.ACTION_VIEW, Uri.parse("https://duckduckgo.com/?q=" + Uri.encode(t.replaceFirst("\\S+ ", "")))));
      decir("Buscando");
    } else if (hay(t, "hola|buenos dias|buenas tardes|buenas noches|que tal")) decir("Hola, amo. ¿En qué le ayudo?", "Saludos, aquí estoy");
    else if (hay(t, "como estas")) decir("Funcionando perfectamente", "Muy bien, lista para ayudarle");
    else if (hay(t, "gracias")) decir("Para servirle", "Con gusto");
    else if (hay(t, "quien eres|tu nombre")) decir("Soy Nova, su asistente");
    else if (hay(t, "chiste")) decir("¿Qué le dice un cable a otro? Somos los intocables", "¿Qué hace una abeja en el gimnasio? Zumba");
    else if (hay(t, "que puedes hacer|ayuda")) decir("Abro aplicaciones, llamo, envío mensajes, pongo alarmas, enciendo la linterna, controlo el volumen y busco en internet");
    else if (hay(t, "adios|descansa|callate|cancela")) { decir("Hasta luego"); h.postDelayed(ocultar, 1200); }
    else decir("No le entendí, ¿puede repetirlo?", "Todavía no sé hacer eso");
  }

  private String numero(String nombre) {
    try (Cursor c = getContentResolver().query(Phone.CONTENT_URI, new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
      String casi = null;
      while (c != null && c.moveToNext()) {
        String n = limpiar(String.valueOf(c.getString(0)));
        if (n.equals(nombre)) return c.getString(1);
        if (casi == null && (" " + n + " ").contains(" " + nombre + " ")) casi = c.getString(1);
      }
      return casi;
    }
  }
}
