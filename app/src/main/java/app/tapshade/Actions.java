package app.tapshade;

import android.accessibilityservice.AccessibilityService;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.widget.Toast;

/** Runs an action on behalf of a visible activity. */
final class Actions {
    // Long enough for our own window to disappear, so it is not in the picture.
    private static final long SCREENSHOT_DELAY_MS = 350;
    private Actions() {}

    static void run(Activity from, Action action, String source) {
        Context app = from.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        switch (action) {
            case SHADE:
                main.post(() -> report(app, source, Shade.open(app)));
                break;
            case SCREENSHOT:
                main.postDelayed(() -> report(app, source, screenshot()), SCREENSHOT_DELAY_MS);
                break;
            case CAMERA:
                report(app, source, start(from, new Intent(from, CameraActivity.class), "opened camera"));
                break;
            case TIMER:
                int minutes = Prefs.timerMinutes(app);
                Intent timer = new Intent(AlarmClock.ACTION_SET_TIMER)
                        .putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
                        .putExtra(AlarmClock.EXTRA_MESSAGE, "TapShade")
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
                String result = start(from, timer, "asked clock for a " + minutes + " min timer");
                report(app, source, result);
                if (!result.startsWith("FAILED")) toast(app, minutes + " minute timer requested");
                break;
            case MENU:
                report(app, source, start(from, new Intent(from, MenuActivity.class), "showed menu"));
                break;
        }
    }

    private static String screenshot() {
        ShadeService service = ShadeService.instance;
        if (service == null) return "FAILED: turn on accessibility for screenshots";
        return service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
                ? "took screenshot" : "FAILED: Android refused the screenshot";
    }

    private static String start(Activity from, Intent intent, String success) {
        try {
            from.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return success;
        } catch (ActivityNotFoundException | SecurityException e) {
            return "FAILED: no app on this phone handles that";
        }
    }

    private static void report(Context app, String source, String result) {
        History.add(app, source, result);
        if (result.startsWith("FAILED")) toast(app, result);
    }

    private static void toast(Context app, String text) { Toast.makeText(app, text, Toast.LENGTH_LONG).show(); }
}
