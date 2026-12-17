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
import com.limelight.nvstream.http.NvHTTP;
import com.limelight.nvstream.http.PairingManager;
import com.limelight.nvstream.http.PairingManager.PairState;
import com.limelight.utils.ServerHelper;

// Nova self-pairing: with no human typing a PIN. Nova (the PC) picks a PIN, pushes host+pin into
// nova.properties over adb, and approves that same PIN on the Sunshine side. This adds the PC by
// address and pairs with the configured PIN -- reusing Moonlight's own add/pair calls -- then
// records the resolved UUID and hands off to streaming (Launch).
public class NovaPair extends Activity {
    private ComputerManagerService.ComputerManagerBinder managerBinder;

    private final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            managerBinder = (ComputerManagerService.ComputerManagerBinder) binder;
            new Thread(new Runnable() { public void run() { pairAndLaunch(); } }).start();
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            managerBinder = null;
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        bindService(new Intent(this, ComputerManagerService.class), conn, Context.BIND_AUTO_CREATE);
    }

    private void pairAndLaunch() {
        final Context ctx = getApplicationContext();
        NovaConfig cfg = new NovaConfig(ctx);
        final String host = cfg.host();
        final String pin = cfg.pin();
        String resultMsg = null;
        boolean paired = false;
        String uuid = null, pcName = null;
        java.security.cert.X509Certificate pairedCert = null;
        try {
            managerBinder.waitForReady();

            // Add the PC by address; addComputerBlocking fills in uuid/name/pairState/cert in place.
            ComputerDetails details = new ComputerDetails();
            details.manualAddress = new ComputerDetails.AddressTuple(host, NvHTTP.DEFAULT_HTTP_PORT);
            if (!managerBinder.addComputerBlocking(details)) {
                resultMsg = "Nova: couldn't reach the PC at " + host;
            } else {
                uuid = details.uuid;
                pcName = details.name;
                if (details.pairState == PairState.PAIRED) {
                    paired = true;
                    pairedCert = details.serverCert;
                } else {
                    NvHTTP http = new NvHTTP(ServerHelper.getCurrentAddressFromComputer(details),
                            details.httpsPort, managerBinder.getUniqueId(), details.serverCert,
                            PlatformBinding.getCryptoProvider(ctx));
                    PairingManager pm = http.getPairingManager();
                    PairState st = pm.pair(http.getServerInfo(true), pin);
                    if (st == PairState.PAIRED) {
                        paired = true;
                        pairedCert = pm.getPairedCert();
                        ComputerDetails known = managerBinder.getComputer(uuid);
                        if (known != null) known.serverCert = pairedCert;
                        managerBinder.invalidateStateForComputer(uuid);
                    } else if (st == PairState.PIN_WRONG) {
                        resultMsg = "Nova: pairing PIN mismatch";
                    } else if (st == PairState.ALREADY_IN_PROGRESS) {
                        resultMsg = "Nova: pairing already in progress";
                    } else {
                        resultMsg = "Nova: pairing failed";
                    }
                }
            }
        } catch (Exception e) {
            resultMsg = "Nova: pairing error" + (e.getMessage() != null ? " (" + e.getMessage() + ")" : "");
        }

        if (paired && uuid != null) {
            String certB64 = null;
            try {
                if (pairedCert != null) {
                    certB64 = android.util.Base64.encodeToString(pairedCert.getEncoded(), android.util.Base64.NO_WRAP);
                }
            } catch (Exception ignored) { }
            NovaConfig.savePaired(ctx, uuid, pcName, certB64);
        }

        final boolean ok = paired;
        final String msg = resultMsg;
        runOnUiThread(new Runnable() {
            public void run() {
                try { unbindService(conn); } catch (Exception ignored) { }
                if (ok) {
                    // Paired: hand off to streaming (resolves the Nova app by name, no stored id).
                    startActivity(new Intent(NovaPair.this, NovaStream.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } else {
                    if (msg != null) Toast.makeText(NovaPair.this, msg, Toast.LENGTH_LONG).show();
                    // Fall back to the normal PC list so the user can finish setup by hand.
                    Launch.openPcList(NovaPair.this);
                }
                finish();
            }
        });
    }
}
