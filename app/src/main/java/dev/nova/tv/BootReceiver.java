package dev.nova.tv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

// TV turned on from off: start the watcher and open Nova.
public class BootReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    NovaService.start(c);
    Launch.open(c);
  }
}
