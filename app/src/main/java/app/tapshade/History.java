package app.tapshade;

import android.content.Context;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** The last few taps, so you can see what the earbuds sent. */
final class History {
    private static final int KEEP = 8;
    private History() {}

    static String read(Context context) { return Prefs.store(context).getString("history", ""); }

    static void add(Context context, String from, String result) {
        String time = new SimpleDateFormat("d MMM HH:mm:ss", Locale.getDefault()).format(new Date());
        StringBuilder out = new StringBuilder(time + "  from " + from + "\n    " + result);
        String[] old = read(context).split("\n(?! )");
        for (int i = 0; i < old.length && i < KEEP - 1; i++) {
            if (!old[i].isEmpty()) out.append('\n').append(old[i]);
        }
        Prefs.store(context).edit().putString("history", out.toString()).apply();
    }
}
