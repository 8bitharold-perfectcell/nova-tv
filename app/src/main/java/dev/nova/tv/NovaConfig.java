package dev.nova.tv;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;

// Runtime config handed to the Nova TV app by the Nova PC over adb, instead of values compiled into
// the APK. Nova pushes "nova.properties" into the app's external files dir
// (/sdcard/Android/data/dev.nova.tv/files/nova.properties):
//   uuid  = the Sunshine host's UUID (once paired, Nova fills this in)
//   name  = the PC's name (shown while connecting)
//   app   = the Sunshine app to launch (e.g. "Nova")
//   appId = the Sunshine app id (optional; speeds up launch)
//   host  = the PC's address, for first-time pairing
//   pin   = the pairing PIN Nova chose, for first-time pairing
final class NovaConfig {
    private final Properties p = new Properties();

    NovaConfig(Context c) {
        try {
            File f = new File(c.getExternalFilesDir(null), "nova.properties");
            if (f.exists()) {
                FileInputStream in = new FileInputStream(f);
                try { p.load(in); } finally { in.close(); }
            }
        } catch (Exception ignored) { }
    }

    String uuid()  { return p.getProperty("uuid", "").trim(); }
    String name()  { return p.getProperty("name", "Nova PC").trim(); }
    String app()   { return p.getProperty("app", "Nova").trim(); }
    String appId() { return p.getProperty("appId", "").trim(); }
    String host()  { return p.getProperty("host", "").trim(); }
    String pin()   { return p.getProperty("pin", "").trim(); }
    // The paired Sunshine server certificate, Base64-encoded DER. Stored here (not just in
    // Moonlight's SQLite DB, which fails to open on some Fire TV / Android TV builds) so a pairing
    // survives a relaunch and we can stream without re-pairing every time.
    String cert()  { return p.getProperty("cert", "").trim(); }

    // After self-pairing succeeds, record the resolved host UUID (and name) so later launches go
    // straight to streaming without pairing again.
    static void savePaired(Context c, String uuid, String name) {
        savePaired(c, uuid, name, null);
    }

    static void savePaired(Context c, String uuid, String name, String certB64) {
        try {
            File f = new File(c.getExternalFilesDir(null), "nova.properties");
            Properties out = new Properties();
            if (f.exists()) {
                FileInputStream in = new FileInputStream(f);
                try { out.load(in); } finally { in.close(); }
            }
            out.setProperty("uuid", uuid);
            if (name != null && name.length() > 0) out.setProperty("name", name);
            if (certB64 != null && certB64.length() > 0) out.setProperty("cert", certB64);
            FileOutputStream os = new FileOutputStream(f);
            try { out.store(os, "Nova TV config"); } finally { os.close(); }
        } catch (Exception ignored) { }
    }
}
