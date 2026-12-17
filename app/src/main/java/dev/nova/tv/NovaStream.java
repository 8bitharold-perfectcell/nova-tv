package dev.nova.tv;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.widget.Toast;

import com.limelight.binding.PlatformBinding;
import com.limelight.computers.ComputerManagerService;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.NvApp;
import com.limelight.nvstream.http.NvHTTP;
import com.limelight.nvstream.http.PairingManager.PairState;
import com.limelight.utils.ServerHelper;

import java.util.List;

// Streams the Nova desktop app straight from the paired PC. Unlike Moonlight's ShortcutTrampoline,
// this resolves the app to launch BY NAME from the live app list (so nothing has to bake in a
// Sunshine app id), and it resolves the PC from the host Nova pushed over adb -- no reliance on a
// stored app id. Reached after NovaPair finishes, or directly on later launches once we're paired.
public class NovaStream extends Activity {
    private ComputerManagerService.ComputerManagerBinder managerBinder;

    private final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            managerBinder = (ComputerManagerService.ComputerManagerBinder) binder;
            new Thread(new Runnable() { public void run() { resolveAndStream(); } }).start();
        }
        @Override public void onServiceDisconnected(ComponentName name) { managerBinder = null; }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        bindService(new Intent(this, ComputerManagerService.class), conn, Context.BIND_AUTO_CREATE);
    }

    private void resolveAndStream() {
        final Context ctx = getApplicationContext();
        final NovaConfig cfg = new NovaConfig(ctx);
        final String host = cfg.host();
        final String wantApp = cfg.app().length() > 0 ? cfg.app() : "Nova";
        String err = null;
        boolean needPair = false;
        ComputerDetails details = null;
        NvApp target = null;
        try {
            managerBinder.waitForReady();

            // Load the server cert we saved at pairing time. We trust this over Moonlight's SQLite
            // DB, which fails to open on some Fire TV / Android TV builds and so never persists the
            // pairing -- without this the app would re-pair on every launch.
            java.security.cert.X509Certificate savedCert = null;
            try {
                String b64 = cfg.cert();
                if (b64.length() > 0) {
                    byte[] der = android.util.Base64.decode(b64, android.util.Base64.NO_WRAP);
                    savedCert = (java.security.cert.X509Certificate) java.security.cert.CertificateFactory
                            .getInstance("X.509").generateCertificate(new java.io.ByteArrayInputStream(der));
                }
            } catch (Exception ignored) { }

            details = new ComputerDetails();
            details.manualAddress = new ComputerDetails.AddressTuple(host, NvHTTP.DEFAULT_HTTP_PORT);
            if (!managerBinder.addComputerBlocking(details)) {
                err = "Nova: couldn't reach the PC at " + host;
            } else if (savedCert == null) {
                // No stored pairing yet: pair now (Nova on the PC approves automatically).
                needPair = true;
            } else if (details.state == ComputerDetails.State.OFFLINE || details.activeAddress == null) {
                err = "Nova: the PC is offline";
            } else {
                if (details.serverCert == null) details.serverCert = savedCert;
                try {
                    NvHTTP http = new NvHTTP(details.activeAddress, details.httpsPort,
                            managerBinder.getUniqueId(), details.serverCert,
                            PlatformBinding.getCryptoProvider(ctx));
                    List<NvApp> apps = http.getAppList();
                    if (apps != null) {
                        for (NvApp a : apps) {
                            if (a != null && a.getAppName() != null && a.getAppName().equalsIgnoreCase(wantApp)) { target = a; break; }
                        }
                    }
                    if (target == null) err = "Nova: the \"" + wantApp + "\" app isn't set up on the PC yet";
                } catch (Exception e) {
                    // The saved cert was rejected (unpaired on the PC side): pair again.
                    needPair = true;
                }
            }
        } catch (Exception e) {
            err = "Nova: " + (e.getMessage() != null ? e.getMessage() : "couldn't start");
        }

        final ComputerDetails fDetails = details;
        final NvApp fApp = target;
        final String fErr = err;
        final boolean fNeedPair = needPair;
        runOnUiThread(new Runnable() {
            public void run() {
                try { unbindService(conn); } catch (Exception ignored) { }
                if (fApp != null && fDetails != null) {
                    ServerHelper.doStart(NovaStream.this, fApp, fDetails, managerBinder);
                } else if (fNeedPair && cfg.host().length() > 0 && cfg.pin().length() > 0) {
                    startActivity(new Intent(NovaStream.this, NovaPair.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } else {
                    if (fErr != null) Toast.makeText(NovaStream.this, fErr, Toast.LENGTH_LONG).show();
                    Launch.openPcList(NovaStream.this);
                }
                finish();
            }
        });
    }
}
