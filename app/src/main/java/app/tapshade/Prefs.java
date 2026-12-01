package app.tapshade;

import android.content.Context;
import android.content.SharedPreferences;

/** User choices. */
final class Prefs {
    private Prefs() {}

    static SharedPreferences store(Context c) { return c.getSharedPreferences("tapshade", Context.MODE_PRIVATE); }

    static Action action(Context c) {
        try {
            return Action.valueOf(store(c).getString("action", Action.SHADE.name()));
        } catch (IllegalArgumentException e) {
            return Action.SHADE;
        }
    }
    static void setAction(Context c, Action a) { store(c).edit().putString("action", a.name()).apply(); }

    static int timerMinutes(Context c) { return store(c).getInt("timer", 5); }
    static void setTimerMinutes(Context c, int v) { store(c).edit().putInt("timer", v).apply(); }

    static int cameraDelay(Context c) { return store(c).getInt("cameraDelay", 0); }
    static void setCameraDelay(Context c, int v) { store(c).edit().putInt("cameraDelay", v).apply(); }

    static boolean speakWhenLocked(Context c) { return store(c).getBoolean("speak", false); }
    static void setSpeakWhenLocked(Context c, boolean v) { store(c).edit().putBoolean("speak", v).apply(); }

    static boolean quickRepeat(Context c) { return store(c).getBoolean("quickRepeat", false); }
    static void setQuickRepeat(Context c, boolean v) { store(c).edit().putBoolean("quickRepeat", v).apply(); }
}
