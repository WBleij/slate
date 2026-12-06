package app.slate.timecode;

import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.Display;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import com.getcapacitor.BridgeActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class MainActivity extends BridgeActivity {
    // the page tells us whether the volume buttons should mark (Settings > Volume buttons mark)
    private volatile boolean volOn = true;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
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
        getBridge().getWebView().addJavascriptInterface(new Object() {
            @JavascriptInterface public void setVol(boolean on) { volOn = on; }
            // a WebView cannot download a blob, so the page hands us the text and we put it in Downloads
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

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (volOn && (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
                runOnUiThread(() -> getBridge().eval("window.dispatchEvent(new Event('slatevol'))", null));
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
}
