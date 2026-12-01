package app.tapshade;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;

/** Invisible. Runs once per earbud tap, acts, and closes. */
public class TapActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        // A recreated activity is not a new tap.
        if (state == null) handleTap();
        finish();
        overridePendingTransition(0, 0);
    }

    private void handleTap() {
        Context app = getApplicationContext();
        Uri referrer = getReferrer();
        String from = referrer == null ? "unknown" : String.valueOf(referrer.getHost());

        boolean usable = getSystemService(PowerManager.class).isInteractive()
                && !getSystemService(KeyguardManager.class).isKeyguardLocked();
        CameraActivity camera = CameraActivity.visible;
        if (usable && camera != null) {
            // Whatever the chosen action, a tap is the shutter while our camera is open.
            History.add(app, from, camera.shutter());
        } else if (usable) {
            Actions.run(this, Prefs.action(app), from);
        } else if (Prefs.speakWhenLocked(app)) {
            History.add(app, from, ReaderService.toggleReading(app));
        } else {
            History.add(app, from, "phone locked, did nothing");
        }
        if ("com.android.bluetooth".equals(from)) QuickRepeat.release(app);
    }
}
