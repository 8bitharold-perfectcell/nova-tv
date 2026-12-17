package dev.nova.tv;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.IBinder;
import android.os.SystemClock;

// Fire TVs mostly sleep instead of powering off, so "boot into Nova" also means
// "wake into Nova": this listens for the screen coming on and opens Nova.
public class NovaService extends Service {
  static void start(Context c) {
    try { c.startService(new Intent(c, NovaService.class)); } catch (Exception ignored) { }
  }

  private long lastOff = 0;
  private final BroadcastReceiver screen = new BroadcastReceiver() {
    @Override public void onReceive(final Context c, Intent i) {
      if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) { lastOff = SystemClock.elapsedRealtime(); return; }
      // only after real standby, not a screen-saver blink
      if (lastOff == 0 || SystemClock.elapsedRealtime() - lastOff < 5000) return;
      new Handler().postDelayed(new Runnable() { public void run() { Launch.open(c); } }, 2500);
    }
  };

  @Override public void onCreate() {
    super.onCreate();
    IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
    f.addAction(Intent.ACTION_SCREEN_OFF);
    registerReceiver(screen, f);
  }

  @Override public void onDestroy() {
    try { unregisterReceiver(screen); } catch (Exception ignored) { }
    super.onDestroy();
  }

  @Override public int onStartCommand(Intent i, int flags, int id) { return START_STICKY; }
  @Override public IBinder onBind(Intent i) { return null; }
}
