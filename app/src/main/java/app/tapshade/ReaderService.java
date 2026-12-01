package app.tapshade;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Optional: reads current notifications through the earbuds. Nothing is stored or sent. */
public class ReaderService extends NotificationListenerService {
    static volatile ReaderService instance;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final AudioAttributes attributes = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build();
    private AudioManager audio;
    private AudioFocusRequest focus;
    private TextToSpeech tts;

    /** Starts reading, or stops if already reading. Call on the main thread. */
    static String toggleReading(Context context) {
        ReaderService service = instance;
        if (service == null) {
            requestRebind(new ComponentName(context, ReaderService.class));
            return "cannot read aloud: notification access is off";
        }
        return service.toggle();
    }

    @Override public void onListenerConnected() { instance = this; }

    @Override public void onListenerDisconnected() {
        instance = null;
        stopReading();
    }

    @Override public void onDestroy() {
        instance = null;
        stopReading();
        super.onDestroy();
    }

    private String toggle() {
        if (tts != null) {
            stopReading();
            return "stopped reading";
        }
        audio = getSystemService(AudioManager.class);
        // Never read private messages out of the phone's speaker.
        if (!bluetoothConnected()) return "not reading: no Bluetooth audio connected";

        String text = SpeechText.build(collect());
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener(change -> {
                    if (change == AudioManager.AUDIOFOCUS_LOSS
                            || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) stopReading();
                }, main)
                .build();
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            focus = null;
            return "not reading: audio is busy";
        }
        tts = new TextToSpeech(this, status -> main.post(() -> speak(status, text)));
        return "reading notifications";
    }

    private void speak(int status, String text) {
        if (tts == null) return; // stopped before the voice engine was ready
        if (status != TextToSpeech.SUCCESS) {
            History.add(this, "TapShade", "no text-to-speech voice available");
            stopReading();
            return;
        }
        tts.setAudioAttributes(attributes);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) {}
            @Override public void onDone(String id) { main.post(ReaderService.this::stopReading); }
            @Override public void onError(String id) { main.post(ReaderService.this::stopReading); }
        });
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tapshade") != TextToSpeech.SUCCESS) {
            stopReading();
        }
    }

    private void stopReading() {
        if (tts != null) {
            tts.setOnUtteranceProgressListener(null);
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        if (focus != null) {
            audio.abandonAudioFocusRequest(focus);
            focus = null;
        }
    }

    private boolean bluetoothConnected() {
        for (AudioDeviceInfo device : audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            int type = device.getType();
            if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                    || type == 26 /* TYPE_BLE_HEADSET, API 31 */) return true;
        }
        return false;
    }

    private List<SpeechText.Item> collect() {
        List<SpeechText.Item> items = new ArrayList<>();
        StatusBarNotification[] active;
        try {
            active = getActiveNotifications();
        } catch (SecurityException e) {
            return items;
        }
        if (active == null) return items;
        Arrays.sort(active, (a, b) -> Long.compare(b.getPostTime(), a.getPostTime()));
        for (StatusBarNotification entry : active) {
            Notification n = entry.getNotification();
            if (entry.isOngoing()
                    || entry.getPackageName().equals(getPackageName())
                    || n.visibility == Notification.VISIBILITY_SECRET
                    || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0
                    || Notification.CATEGORY_TRANSPORT.equals(n.category)) continue;
            CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence body = n.extras.getCharSequence(Notification.EXTRA_TEXT);
            if (title == null && body == null) continue;
            items.add(new SpeechText.Item(appName(entry.getPackageName()), text(title), text(body)));
        }
        return items;
    }

    private static String text(CharSequence value) { return value == null ? "" : value.toString(); }

    private String appName(String packageName) {
        PackageManager pm = getPackageManager();
        try {
            return pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }
}
