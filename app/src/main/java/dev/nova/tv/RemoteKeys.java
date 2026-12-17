package dev.nova.tv;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.LinearLayout;
import android.widget.TextView;

// While a console is on screen (an HDMI input), the remote's Menu (☰) button opens a small Nova
// panel over the game: "Back to Nova" or "Keep playing". The console controller can't reach the
// TV, so the TV remote is the way back. Runs as an accessibility service so it sees the remote's
// buttons before the TV's HDMI player does, and draws over the picture without stopping it.
public class RemoteKeys extends AccessibilityService {
  private static final String[] CONSOLE_SCREENS = { "com.amazon.tv.inputpreference.service", "com.amazon.tv.livetv", "com.mediatek.tvinput" };
  private static final String[] OVERLAYS = { "com.amazon.media.recommendations", "com.android.systemui", "com.amazon.vizzini",
      "com.amazon.tv.notification", "com.amazon.tv.alexa", "com.amazon.alexa", "com.amazon.device.sale.service", "com.amazon.tv.oobe" };
  private static final String[] ITEMS ={ "Back to Nova", "Keep playing" };

  private String front = "";
  private LinearLayout panel;
  private TextView[] rows;
  private int sel;

  @Override public void onAccessibilityEvent(AccessibilityEvent e) {
    if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
    String pkg = e.getPackageName().toString();
    if (pkg.equals(getPackageName())) return;
    // pop-ups over the picture ("Input switched", Alexa, notifications) don't change what's on screen
    for (String p : OVERLAYS) if (pkg.startsWith(p)) return;
    front = pkg;
    if (!onConsole()) hide();
  }

  @Override public void onInterrupt() { }

  private boolean onConsole() {
    for (String p : CONSOLE_SCREENS) if (p.equals(front)) return true;
    return false;
  }

  @Override protected boolean onKeyEvent(KeyEvent k) {
    int code = k.getKeyCode();
    boolean down = k.getAction() == KeyEvent.ACTION_DOWN;
    if (panel == null) {
      if (code == KeyEvent.KEYCODE_MENU && onConsole()) { if (down && k.getRepeatCount() == 0) show(); return true; }
      return false;
    }
    // the panel is up: it owns the remote until it closes
    if (!down) return true;
    switch (code) {
      case KeyEvent.KEYCODE_DPAD_UP: move(-1); break;
      case KeyEvent.KEYCODE_DPAD_DOWN: move(1); break;
      case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_BUTTON_A: pick(); break;
      case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_MENU: hide(); break;
      case KeyEvent.KEYCODE_HOME: hide(); return false;
      default: break;
    }
    return true;
  }

  private void pick() {
    int s = sel;
    hide();
    if (s == 0) Launch.open(this);
  }

  private void move(int d) { sel = (sel + d + ITEMS.length) % ITEMS.length; paint(); }

  private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

  private void show() {
    sel = 0;
    panel = new LinearLayout(this);
    panel.setOrientation(LinearLayout.VERTICAL);
    panel.setPadding(dp(28), dp(24), dp(28), dp(24));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(Color.argb(235, 14, 16, 28));
    bg.setCornerRadius(dp(18));
    bg.setStroke(dp(1), Color.argb(70, 255, 255, 255));
    panel.setBackground(bg);
    TextView title = new TextView(this);
    title.setText("Nova");
    title.setTextColor(Color.WHITE);
    title.setTextSize(26);
    title.setTypeface(Typeface.DEFAULT_BOLD);
    title.setPadding(dp(6), 0, 0, dp(14));
    panel.addView(title);
    rows = new TextView[ITEMS.length];
    for (int i = 0; i < ITEMS.length; i++) {
      TextView t = new TextView(this);
      t.setText(ITEMS[i]);
      t.setTextSize(20);
      t.setPadding(dp(18), dp(12), dp(18), dp(12));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(300), LinearLayout.LayoutParams.WRAP_CONTENT);
      lp.topMargin = dp(6);
      panel.addView(t, lp);
      rows[i] = t;
    }
    TextView hint = new TextView(this);
    hint.setText("☰ or Back to close");
    hint.setTextColor(Color.argb(150, 255, 255, 255));
    hint.setTextSize(13);
    hint.setPadding(dp(6), dp(14), 0, 0);
    panel.addView(hint);
    paint();
    WindowManager.LayoutParams wp = new WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        PixelFormat.TRANSLUCENT);
    wp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
    wp.x = dp(48);
    try { ((WindowManager) getSystemService(WINDOW_SERVICE)).addView(panel, wp); } catch (Exception e) { panel = null; }
  }

  private void paint() {
    for (int i = 0; i < rows.length; i++) {
      GradientDrawable b = new GradientDrawable();
      b.setCornerRadius(dp(12));
      b.setColor(i == sel ? Color.WHITE : Color.argb(28, 255, 255, 255));
      rows[i].setBackground(b);
      rows[i].setTextColor(i == sel ? Color.rgb(14, 16, 28) : Color.WHITE);
    }
  }

  private void hide() {
    if (panel == null) return;
    try { ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(panel); } catch (Exception ignored) { }
    panel = null;
    rows = null;
  }
}
