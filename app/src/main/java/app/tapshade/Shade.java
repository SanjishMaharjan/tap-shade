package app.tapshade;

import android.annotation.SuppressLint;
import android.content.Context;

/** Opens the notification shade by whichever method is available. */
final class Shade {
    private Shade() {}

    /** Returns a short description of what happened, for the history list. */
    @SuppressLint("WrongConstant")
    static String open(Context context) {
        ShadeService service = ShadeService.instance;
        if (service != null && service.openShade()) return "opened shade (accessibility)";
        try {
            // Hidden API, but it only needs EXPAND_STATUS_BAR, so it still works
            // when Xiaomi has switched the accessibility service off.
            Object statusBar = context.getSystemService("statusbar");
            statusBar.getClass().getMethod("expandNotificationsPanel").invoke(statusBar);
            return "asked system to open shade";
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "FAILED to open shade: turn on accessibility";
        }
    }
}
