package app.tapshade;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

/** Exists only for performGlobalAction; it subscribes to no accessibility events. */
public class ShadeService extends AccessibilityService {
    static volatile ShadeService instance;

    @Override protected void onServiceConnected() { instance = this; }

    @Override public boolean onUnbind(Intent intent) {
        instance = null;
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    boolean openShade() { return performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS); }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}
    @Override public void onInterrupt() {}
}
