package app.tapshade;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHeadset;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

/**
 * Experimental. After an assistant tap Android ignores the earbuds for about 5 s, waiting for an
 * assistant to start and finish. Starting and stopping a voice session straight away ends that wait.
 * It opens the call audio link, which would interrupt music, so it is skipped while music plays.
 */
final class QuickRepeat {
    private static final long SESSION_MS = 400;
    private QuickRepeat() {}

    static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT < 31
                || c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    static void release(Context app) {
        if (!Prefs.quickRepeat(app) || !allowed(app)) return;
        if (app.getSystemService(AudioManager.class).isMusicActive()) return;
        BluetoothManager manager = app.getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        if (adapter == null) return;
        adapter.getProfileProxy(app, new BluetoothProfile.ServiceListener() {
            @Override public void onServiceConnected(int profile, BluetoothProfile proxy) {
                endWait(app, adapter, (BluetoothHeadset) proxy);
            }
            @Override public void onServiceDisconnected(int profile) {}
        }, BluetoothProfile.HEADSET);
    }

    @SuppressLint("MissingPermission")
    private static void endWait(Context app, BluetoothAdapter adapter, BluetoothHeadset headset) {
        BluetoothDevice started = null;
        try {
            for (BluetoothDevice device : headset.getConnectedDevices()) {
                if (headset.startVoiceRecognition(device)) {
                    started = device;
                    break;
                }
            }
        } catch (SecurityException e) {
            History.add(app, "TapShade", "quick repeat refused by Android");
        }
        BluetoothDevice device = started;
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                if (device != null) headset.stopVoiceRecognition(device);
            } catch (SecurityException ignored) {
                // Permission was revoked meanwhile; Android ends the session itself.
            }
            adapter.closeProfileProxy(BluetoothProfile.HEADSET, headset);
        }, SESSION_MS);
    }
}
