package dev.nova.tv;

import android.content.Context;
import android.content.Intent;

import com.limelight.AppView;
import com.limelight.Game;
import com.limelight.PcView;
import com.limelight.ShortcutTrampoline;

// Opens Nova on the TV: streams the "Nova" app from the paired PC (Sunshine). Unlike the old thin
// launcher, this fork IS the streaming client, so it drives its own ShortcutTrampoline. The host
// comes from runtime config Nova pushes over adb (NovaConfig) -- nothing is baked into the APK.
final class Launch {
  static void open(Context c) {
    NovaConfig cfg = new NovaConfig(c);
    if (cfg.uuid().length() > 0) {
      try {
        Intent i = new Intent(c, ShortcutTrampoline.class);
        i.putExtra(AppView.UUID_EXTRA, cfg.uuid());
        i.putExtra(AppView.NAME_EXTRA, cfg.name());
        i.putExtra(Game.EXTRA_APP_NAME, cfg.app());
        if (cfg.appId().length() > 0) i.putExtra(Game.EXTRA_APP_ID, cfg.appId());
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        c.startActivity(i);
        return;
      } catch (Exception ignored) { }
    }
    // Not paired yet (or the stream launch failed): fall back to the normal PC list so setup and
    // pairing can still happen. Nova's self-pairing (NovaPair) fills in the config above.
    openPcList(c);
  }

  // Moonlight's normal host-list UI, reached only as a first-run / fallback path.
  static void openPcList(Context c) {
    try {
      Intent home = new Intent(c, PcView.class);
      home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      c.startActivity(home);
    } catch (Exception ignored) { }
  }
}
