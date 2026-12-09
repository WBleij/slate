package app.slate.timecode;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.AdvertiseCallback;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.AdvertiseSettings;
import android.bluetooth.le.BluetoothLeAdvertiser;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import android.net.Uri;
import android.os.Build;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Display;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.getcapacitor.BridgeActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Locale;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

public class MainActivity extends BridgeActivity {
    // the page tells us whether the volume buttons should mark (Settings > Volume buttons mark)
    // Voice slate: a WebView has no speech voices of its own, so the phone's own text-to-speech speaks
    private TextToSpeech tts;
    private volatile boolean ttsReady = false;
    private volatile boolean volOn = true;
    private long lastVolPass = 0; // last time a volume button changed the real volume (its slider is then on screen)

    // ---- Bluetooth: scan for Tentacle Sync (manufacturer 0x043F) and hand every raw advert to the page ----
    private ScanCallback scanCb;
    private boolean scanWanted = false;
    private int heard = 0;
    private long lastRep = 0, lastHit = 0, lastRestart = 0;
    private int restarts = 0;
    private final Handler wd = new Handler(Looper.getMainLooper());

    // The Sync E adverts sometimes stop reaching us after a few minutes: restart the scan after 4 s of silence.
    private final Runnable wdTick = new Runnable() {
        @Override public void run() {
            if (scanCb == null || !scanWanted) return;
            long now = SystemClock.elapsedRealtime();
            if (now - lastHit > 4000 && now - lastRestart > 6000) {
                try {
                    BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
                    android.bluetooth.le.BluetoothLeScanner sc = bm.getAdapter().getBluetoothLeScanner();
                    sc.stopScan(scanCb);
                    sc.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanCb);
                    restarts++;
                    js("window.__bleRestarts=" + restarts);
                } catch (Exception ignored) { }
                lastRestart = now;
            }
            wd.postDelayed(this, 2000);
        }
    };

    private String[] blePerms() {
        return Build.VERSION.SDK_INT >= 31
            ? new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.ACCESS_FINE_LOCATION}
            : new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
    }

    private void js(String code) { runOnUiThread(() -> getBridge().eval(code, null)); }

    private void bleBegin() {
        scanWanted = true;
        for (String p : blePerms()) {
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, blePerms(), 77);
                js("window.__bleErr&&window.__bleErr('ask')");
                return;
            }
        }
        try {
            BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
            BluetoothAdapter ad = bm == null ? null : bm.getAdapter();
            if (ad == null) { js("window.__bleErr&&window.__bleErr('off')"); return; }
            if (!ad.isEnabled()) { // Android shows its own "turn on Bluetooth?" box; we carry on when the person says yes
                try { startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), 78); js("window.__bleErr&&window.__bleErr('ask')"); }
                catch (Exception e) { js("window.__bleErr&&window.__bleErr('off')"); }
                return;
            }
            StringBuilder dbg = new StringBuilder();
            for (String p : blePerms()) dbg.append(p.substring(p.lastIndexOf('.') + 1)).append('=').append(ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED ? 'y' : 'n').append(' ');
            try { android.location.LocationManager lm = (android.location.LocationManager) getSystemService(LOCATION_SERVICE); dbg.append("locationOn=").append(Build.VERSION.SDK_INT >= 28 ? lm.isLocationEnabled() : true).append(' '); } catch (Exception ignored) { }
            dbg.append("sdk=").append(Build.VERSION.SDK_INT);
            js("window.__bleDbg=" + org.json.JSONObject.quote(dbg.toString()));
            if (scanCb != null) return;
            scanCb = new ScanCallback() {
                @Override public void onScanResult(int type, ScanResult r) {
                    if (r.getScanRecord() == null) return;
                    heard++;
                    long nowMs = SystemClock.elapsedRealtime();
                    if (nowMs - lastRep > 500) { lastRep = nowMs; js("window.__bleCnt&&window.__bleCnt(" + heard + ")"); }
                    if (r.getScanRecord().getManufacturerSpecificData(0x043F) == null) return; // only Tentacle Sync
                    lastHit = nowMs;
                    byte[] b = r.getScanRecord().getBytes();
                    StringBuilder h = new StringBuilder();
                    for (byte x : b) h.append(String.format("%02x", x));
                    long age = (SystemClock.elapsedRealtimeNanos() - r.getTimestampNanos()) / 1000000L;
                    js("window.__bleRaw&&window.__bleRaw('" + h + "'," + r.getRssi() + ",'" + r.getDevice().getAddress() + "'," + age + ")");
                }
                @Override public void onScanFailed(int code) { scanCb = null; js("window.__bleErr&&window.__bleErr('fail" + code + "')"); }
            };
            ad.getBluetoothLeScanner().startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), scanCb);
            lastHit = SystemClock.elapsedRealtime();
            wd.removeCallbacks(wdTick);
            wd.postDelayed(wdTick, 2000);
            js("window.__bleErr&&window.__bleErr('')");
        } catch (Exception e) { scanCb = null; js("window.__bleErr&&window.__bleErr('fail')"); }
    }

    private void bleEnd() {
        scanWanted = false;
        wd.removeCallbacks(wdTick);
        try {
            BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
            if (scanCb != null && bm != null && bm.getAdapter() != null && bm.getAdapter().getBluetoothLeScanner() != null)
                bm.getAdapter().getBluetoothLeScanner().stopScan(scanCb);
        } catch (Exception ignored) { }
        scanCb = null;
    }

    // ---- Link: phone to phone over Bluetooth adverts (manufacturer id 0xFFFF = test id, 20 bytes max) ----
    private ScanCallback linkScan;
    private AdvertiseCallback linkAdv;

    // ---- Link over Wi-Fi: UDP broadcast on port 47474, the same bytes as the Bluetooth adverts ----
    private volatile java.net.DatagramSocket udp;
    private android.net.wifi.WifiManager.MulticastLock udpLock;

    private volatile boolean udpStarting;

    private void udpBegin() {
        if (udp != null || udpStarting) return;
        udpStarting = true;
        // everything on a worker thread: socket calls on the UI thread can throw NetworkOnMainThreadException
        new Thread(() -> {
            try {
                android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
                if (wm != null) { udpLock = wm.createMulticastLock("slate"); udpLock.setReferenceCounted(false); udpLock.acquire(); }
                final java.net.DatagramSocket s = new java.net.DatagramSocket(null);
                s.setReuseAddress(true); s.setBroadcast(true); s.bind(new java.net.InetSocketAddress(47474));
                udp = s;
                byte[] buf = new byte[64];
                while (!s.isClosed()) {
                    try {
                        java.net.DatagramPacket p = new java.net.DatagramPacket(buf, buf.length);
                        s.receive(p);
                        StringBuilder h = new StringBuilder();
                        for (int i = 0; i < p.getLength(); i++) h.append(String.format("%02x", buf[i]));
                        js("window.__linkRx&&window.__linkRx('" + h + "',0,0,1)");
                    } catch (Exception e) { if (s.isClosed()) break; }
                }
            } catch (Exception e) { udp = null; }
            udpStarting = false;
        }, "slate-udp").start();
    }

    private void udpSend(String hex) {
        final java.net.DatagramSocket s = udp;
        if (s == null) return;
        final byte[] b = new byte[hex.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
        new Thread(() -> {
            try {
                ArrayList<java.net.InetAddress> to = new ArrayList<>();
                for (java.util.Enumeration<java.net.NetworkInterface> e = java.net.NetworkInterface.getNetworkInterfaces(); e != null && e.hasMoreElements();) {
                    java.net.NetworkInterface ni = e.nextElement();
                    if (!ni.isUp() || ni.isLoopback()) continue;
                    for (java.net.InterfaceAddress ia : ni.getInterfaceAddresses()) if (ia.getBroadcast() != null) to.add(ia.getBroadcast());
                }
                for (int k = 0; k < 3; k++) { // sent 3 times: UDP can lose one
                    for (java.net.InetAddress a : to) s.send(new java.net.DatagramPacket(b, b.length, a, 47474));
                    Thread.sleep(15);
                }
            } catch (Exception ignored) { }
        }).start();
    }

    private void linkBegin() {
        udpBegin(); // Wi-Fi works even when Bluetooth is off or not allowed
        for (String p : blePerms())
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, blePerms(), 79);
                js("window.__linkErr&&window.__linkErr('ask')");
                return;
            }
        try {
            BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
            BluetoothAdapter ad = bm == null ? null : bm.getAdapter();
            if (ad == null) { js("window.__linkErr&&window.__linkErr('off')"); return; }
            if (!ad.isEnabled()) {
                try { startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), 80); js("window.__linkErr&&window.__linkErr('ask')"); }
                catch (Exception e) { js("window.__linkErr&&window.__linkErr('off')"); }
                return;
            }
            if (linkScan != null) { js("window.__linkErr&&window.__linkErr('')"); return; }
            linkScan = new ScanCallback() {
                @Override public void onScanResult(int type, ScanResult r) {
                    if (r.getScanRecord() == null) return;
                    byte[] d = r.getScanRecord().getManufacturerSpecificData(0xFFFF);
                    if (d == null) return;
                    StringBuilder h = new StringBuilder();
                    for (byte x : d) h.append(String.format("%02x", x));
                    long age = (SystemClock.elapsedRealtimeNanos() - r.getTimestampNanos()) / 1000000L; // how long ago it really arrived
                    js("window.__linkRx&&window.__linkRx('" + h + "'," + r.getRssi() + "," + age + ")");
                }
                @Override public void onScanFailed(int code) { linkScan = null; js("window.__linkErr&&window.__linkErr('fail" + code + "')"); }
            };
            ScanFilter f = new ScanFilter.Builder().setManufacturerData(0xFFFF, new byte[0], new byte[0]).build();
            ArrayList<ScanFilter> fl = new ArrayList<>(); fl.add(f);
            ad.getBluetoothLeScanner().startScan(fl, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), linkScan);
            js("window.__linkErr&&window.__linkErr('')");
        } catch (Exception e) { linkScan = null; js("window.__linkErr&&window.__linkErr('fail')"); }
    }

    private void linkSend(String hex, int ms) {
        udpSend(hex);
        try {
            BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
            BluetoothLeAdvertiser adv = bm.getAdapter().getBluetoothLeAdvertiser();
            if (adv == null) { js("window.__linkErr&&window.__linkErr('noadv')"); return; }
            if (linkAdv != null) adv.stopAdvertising(linkAdv);
            byte[] b = new byte[hex.length() / 2];
            for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
            linkAdv = new AdvertiseCallback() {
                @Override public void onStartFailure(int code) { js("window.__linkErr&&window.__linkErr('adv" + code + "')"); }
            };
            adv.startAdvertising(
                new AdvertiseSettings.Builder().setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY).setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH).setConnectable(false).setTimeout(ms).build(),
                new AdvertiseData.Builder().setIncludeDeviceName(false).addManufacturerData(0xFFFF, b).build(), linkAdv);
        } catch (Exception e) { js("window.__linkErr&&window.__linkErr('advfail')"); }
    }

    private void linkEnd() {
        try {
            BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
            if (linkScan != null) bm.getAdapter().getBluetoothLeScanner().stopScan(linkScan);
            if (linkAdv != null && bm.getAdapter().getBluetoothLeAdvertiser() != null) bm.getAdapter().getBluetoothLeAdvertiser().stopAdvertising(linkAdv);
        } catch (Exception ignored) { }
        linkScan = null; linkAdv = null;
        try { if (udp != null) udp.close(); if (udpLock != null && udpLock.isHeld()) udpLock.release(); } catch (Exception ignored) { }
        udp = null;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == 79) { boolean g = res.length > 0; for (int r : res) if (r != PackageManager.PERMISSION_GRANTED) g = false; if (g) linkBegin(); else js("window.__linkErr&&window.__linkErr('perm')"); return; }
        if (code != 77) return;
        boolean ok = res.length > 0;
        for (int r : res) if (r != PackageManager.PERMISSION_GRANTED) ok = false;
        if (ok && scanWanted) bleBegin(); else js("window.__bleErr&&window.__bleErr('perm')");
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 80) { if (res == RESULT_OK) linkBegin(); else js("window.__linkErr&&window.__linkErr('off')"); return; }
        if (req != 78) return;
        if (res == RESULT_OK && scanWanted) bleBegin(); else js("window.__bleErr&&window.__bleErr('off')");
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideBars();
        try { // ask for the highest refresh rate at the current resolution
            Display d = getWindowManager().getDefaultDisplay();
            Display.Mode cur = d.getMode(), best = cur;
            for (Display.Mode m : d.getSupportedModes()) {
                if (m.getPhysicalWidth() == cur.getPhysicalWidth() && m.getPhysicalHeight() == cur.getPhysicalHeight()
                        && m.getRefreshRate() > best.getRefreshRate()) best = m;
            }
            WindowManager.LayoutParams p = getWindow().getAttributes();
            p.preferredDisplayModeId = best.getModeId();
            getWindow().setAttributes(p);
        } catch (Exception ignored) { }
        try {
            tts = new TextToSpeech(this, st -> {
                ttsReady = st == TextToSpeech.SUCCESS;
                if (!ttsReady) return;
                try { tts.setLanguage(Locale.US); } catch (Exception ignored) { }
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) { js("window.__ttsEv&&window.__ttsEv('start')"); }
                    @Override public void onDone(String id) { js("window.__ttsEv&&window.__ttsEv('done')"); }
                    @Override public void onError(String id) { js("window.__ttsEv&&window.__ttsEv('error')"); }
                });
            });
        } catch (Exception ignored) { }
        getBridge().getWebView().addJavascriptInterface(new Object() {
            @JavascriptInterface public void speak(String text, float rate) {
                runOnUiThread(() -> {
                    if (tts == null || !ttsReady) { js("window.__ttsEv&&window.__ttsEv('noengine')"); return; }
                    try {
                        tts.setSpeechRate(rate);
                        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "slate") != TextToSpeech.SUCCESS) js("window.__ttsEv&&window.__ttsEv('error')");
                    } catch (Exception e) { js("window.__ttsEv&&window.__ttsEv('error')"); }
                });
            }
            @JavascriptInterface public void speakStop() { runOnUiThread(() -> { try { if (tts != null) tts.stop(); } catch (Exception ignored) { } }); }
            @JavascriptInterface public int ttsVoices() { try { return ttsReady ? tts.getVoices().size() : -1; } catch (Exception e) { return -1; } }
            @JavascriptInterface public void bleStart() { runOnUiThread(() -> bleBegin()); }
            @JavascriptInterface public void bleStop() { runOnUiThread(() -> bleEnd()); }
            @JavascriptInterface public void linkStart() { runOnUiThread(() -> linkBegin()); }
            @JavascriptInterface public void linkStop() { runOnUiThread(() -> linkEnd()); }
            @JavascriptInterface public void linkSend(String hex, int ms) { runOnUiThread(() -> MainActivity.this.linkSend(hex, ms)); }
            @JavascriptInterface public String audioInputs() { // which microphones Android sees (for the cable)
                try {
                    AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
                    StringBuilder b = new StringBuilder();
                    for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_INPUTS)) {
                        int t = d.getType();
                        String n = t == 15 ? "phone mic" : t == 3 ? "headset mic" : t == 4 ? "headphones" : t == 11 ? "usb" : t == 22 ? "usb headset" : t == 7 ? "bluetooth" : "type " + t;
                        if (b.indexOf(n) < 0) b.append(b.length() > 0 ? ", " : "").append(n);
                    }
                    return b.toString();
                } catch (Exception e) { return "?"; }
            }
            @JavascriptInterface public void setVol(boolean on) { volOn = on; }
            @JavascriptInterface public String modes() { // screen modes, for the frame log
                try {
                    Display d = getWindowManager().getDefaultDisplay();
                    StringBuilder sb = new StringBuilder();
                    for (Display.Mode m : d.getSupportedModes()) sb.append(m.getPhysicalWidth()).append('x').append(m.getPhysicalHeight()).append('@').append(m.getRefreshRate()).append(' ');
                    return sb.append("| now ").append(d.getRefreshRate()).toString();
                } catch (Exception e) { return "n/a"; }
            }
            // a WebView cannot download a blob, so the page hands us the text and we put it in Downloads
            @JavascriptInterface public int mediaVol() {
                AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
                return am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            }
            @JavascriptInterface public void setMediaVol(int pct) {
                AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
                int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                try { am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(Math.max(0, Math.min(100, pct)) * max / 100f), 0); } catch (Exception ignored) { }
            }
            @JavascriptInterface public void openUrl(String u) {
                runOnUiThread(() -> { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (Exception ignored) { } });
            }
            @JavascriptInterface public void shareText(String title, String text) {
                runOnUiThread(() -> {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("text/plain");
                    i.putExtra(Intent.EXTRA_SUBJECT, title);
                    i.putExtra(Intent.EXTRA_TEXT, text);
                    startActivity(Intent.createChooser(i, title));
                });
            }
            @JavascriptInterface public boolean saveFile(String name, String text) {
                try {
                    byte[] b = text.getBytes("UTF-8");
                    if (Build.VERSION.SDK_INT >= 29) {
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.Downloads.DISPLAY_NAME, name);
                        v.put(MediaStore.Downloads.MIME_TYPE, "text/csv");
                        v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                        Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                        if (u == null) return false;
                        try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(b); }
                    } else {
                        try (OutputStream o = new FileOutputStream(new File(getExternalFilesDir(null), name))) { o.write(b); }
                    }
                    return true;
                } catch (Exception e) { return false; }
            }
        }, "SlateNative");
    }

    private void hideBars() { // full screen; swipe from an edge shows the bars for a moment
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        c.hide(WindowInsetsCompat.Type.systemBars());
        c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideBars();
    }

    // volume up = normal volume. volume down = MARK, unless the volume slider is still showing (then it lowers the volume).
    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        long t = System.currentTimeMillis();
        if (k == KeyEvent.KEYCODE_VOLUME_UP) {
            lastVolPass = t;
        } else if (k == KeyEvent.KEYCODE_VOLUME_DOWN && volOn) {
            if (t - lastVolPass > 2500) {
                if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
                    runOnUiThread(() -> getBridge().eval("window.dispatchEvent(new Event('slatevol'))", null));
                } else if (e.getAction() == KeyEvent.ACTION_UP) {
                    runOnUiThread(() -> getBridge().eval("window.dispatchEvent(new Event('slatevolup'))", null));
                }
                return true;
            }
            lastVolPass = t;
        }
        return super.dispatchKeyEvent(e);
    }
}
