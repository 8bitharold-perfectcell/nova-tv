package dev.nova.tv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

// Nova's launcher entry: start the wake watcher and go straight into streaming, no host-list UI.
// First run, when Nova has pushed a host + pin but we haven't paired yet, detours through NovaPair
// to self-pair; after that there's a UUID and we stream directly.
public class NovaActivity extends Activity {
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);

    // Some Fire TV / Android TV builds don't pre-create the app's databases/ directory, and
    // Moonlight opens its computers DB by absolute path (which won't create the parent). Without
    // this, every launch hits SQLITE_CANTOPEN, the paired cert is never stored, and we fall back to
    // re-pairing each time. Create the directory up front so a pairing actually persists.
    try {
      java.io.File dbDir = getDatabasePath("computers.db").getParentFile();
      if (dbDir != null && !dbDir.exists()) dbDir.mkdirs();
    } catch (Exception ignored) { }

    NovaService.start(this);

    NovaConfig cfg = new NovaConfig(this);
    if (cfg.uuid().length() > 0) {
      // Already paired: go straight to streaming Nova (resolves the app by name, no stored id).
      startActivity(new Intent(this, NovaStream.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    } else if (cfg.host().length() > 0 && cfg.pin().length() > 0) {
      // First run: Nova pushed a host + pin, so self-pair, then NovaPair hands off to NovaStream.
      startActivity(new Intent(this, NovaPair.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    } else {
      // Nothing configured yet: fall back to the normal host list so setup can still happen.
      Launch.openPcList(this);
    }
    finish();
  }
}
