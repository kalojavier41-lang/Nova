package nova.app;
import android.content.Context;
import android.graphics.*;
import android.view.View;

public class Orb extends View {
  private final Paint p = new Paint(1);
  private float a;
  public boolean activo;
  public Orb(Context c) { super(c); }
  protected void onDraw(Canvas c) {
    float x = getWidth() / 2f, y = getHeight() / 2f, r = Math.min(x, y) * .9f;
    a += activo ? 5 : 1.5f;
    p.setStyle(Paint.Style.STROKE); p.setColor(0xffff3b3b);
    for (int i = 0; i < 3; i++) {
      float q = r * (1 - i * .14f), s = i == 1 ? -a : a * (i + 1) / 2;
      p.setStrokeWidth(r * (i == 1 ? .06f : .025f));
      for (int k = 0; k < 4; k++) c.drawArc(x - q, y - q, x + q, y + q, s + k * 90, 60 - i * 10, false, p);
    }
    p.setStrokeWidth(2);
    float[] X = new float[30], Y = new float[30];
    for (int i = 0; i < 30; i++) {
      double h = 1 - i / 14.5, m = Math.sqrt(1 - h * h), g = i * 2.4 + a / 60;
      X[i] = x + (float) (m * Math.cos(g)) * r * .6f; Y[i] = y + (float) h * r * .6f;
      c.drawCircle(X[i], Y[i], r * .015f, p);
      for (int j = 0; j < i; j++) if (Math.hypot(X[i] - X[j], Y[i] - Y[j]) < r * .35) c.drawLine(X[i], Y[i], X[j], Y[j], p);
    }
    p.setStyle(Paint.Style.FILL);
    float n = r * (activo ? .24f + .05f * (float) Math.sin(a / 8) : .15f);
    p.setColor(0x66ff3b3b); c.drawCircle(x, y, n * 1.7f, p);
    p.setColor(0xffffe8e0); c.drawCircle(x, y, n, p);
    postInvalidateDelayed(activo ? 33 : 66);
  }
}
