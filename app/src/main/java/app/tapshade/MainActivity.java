package app.tapshade;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Pick what a tap does, then finish setup. Rebuilt whenever something changes. */
public class MainActivity extends Activity {
    private ScrollView scroll;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        int y = scroll.getScrollY();
        LinearLayout page = Ui.column(this);
        int p = Ui.dp(this, 16);
        page.setPadding(p, p, p, p * 2);

        boolean answers = getPackageName().equals(currentHandler());
        boolean accessible = ShadeService.instance != null;
        Action action = Prefs.action(this);
        boolean needsAccess = action == Action.SCREENSHOT && !accessible;
        header(page, !answers ? "Finish setup: choose TapShade below"
                : needsAccess ? "Screenshots need accessibility"
                : "Ready. Triple tap: " + action.title, answers && !needsAccess);
        actions(page, action);
        setup(page, answers, accessible);
        extras(page);
        history(page);

        scroll.removeAllViews();
        scroll.addView(page);
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private void header(LinearLayout page, String status, boolean good) {
        page.addView(Ui.bold(Ui.text(this, "TapShade", 28, R.color.ink)));
        TextView line = Ui.bold(Ui.text(this, (good ? "●  " : "▲  ") + status, 14, good ? R.color.good : R.color.warn));
        line.setPadding(0, Ui.dp(this, 4), 0, 0);
        page.addView(line);
    }

    private void actions(LinearLayout page, Action chosen) {
        LinearLayout card = Ui.card(page, "When I tap my earbuds");
        for (Action action : Action.values()) {
            card.addView(Ui.actionRow(this, action, action == chosen, () -> choose(action)));
            if (action != chosen) continue;
            if (action == Action.TIMER) {
                option(card, "Length", Ui.chips(this, new int[] {1, 3, 5, 10, 25}, Prefs.timerMinutes(this),
                        " min", "", v -> { Prefs.setTimerMinutes(this, v); render(); }));
            } else if (action == Action.CAMERA) {
                option(card, "Self-timer", Ui.chips(this, new int[] {0, 3, 10}, Prefs.cameraDelay(this),
                        " s", "Off", v -> { Prefs.setCameraDelay(this, v); render(); }));
            }
        }
        Ui.gap(card, 8);
        card.addView(Ui.button(this, "Try " + chosen.title, true, () -> {
            Actions.run(this, chosen, "test");
        }));
    }

    private void option(LinearLayout card, String label, LinearLayout chips) {
        TextView name = Ui.text(this, label, 13, R.color.muted);
        name.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        card.addView(name);
        card.addView(chips);
        Ui.gap(card, 8);
    }

    private void choose(Action action) {
        Prefs.setAction(this, action);
        render();
        if (action == Action.CAMERA
                && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.CAMERA}, 1);
        }
    }

    private void setup(LinearLayout page, boolean answers, boolean accessible) {
        LinearLayout card = Ui.card(page, "Setup");
        String current = currentHandler();
        step(card, "Earbuds", "In soundcore, set Triple Press to Voice Assistant", null, null, null);
        if (answers) step(card, "Answers the earbuds", "TapShade is chosen", true, null, null);
        else if (current == null) step(card, "Answers the earbuds", "Pick TapShade, then Always", false, "Choose",
                () -> open(new Intent(Intent.ACTION_VOICE_COMMAND)));
        else step(card, "Answers the earbuds", current + " is chosen. Clear its defaults, then come back", false,
                "Clear", () -> openAppInfo(current));
        step(card, "Accessibility", accessible ? "On" : "Needed for screenshots; helps the shade open", accessible,
                accessible ? null : "Turn on", () -> open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        step(card, "Autostart", "Stops Xiaomi from closing TapShade", null, "Open", this::openAutostart);
        step(card, "Battery", "Set to No restrictions", null, "Open", () -> openAppInfo(getPackageName()));
    }

    /** done: true, false, or null when Android cannot tell us. */
    private void step(LinearLayout card, String title, String detail, Boolean done, String label, Runnable go) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(this, 56));
        int mark = done == null ? R.color.muted : done ? R.color.good : R.color.warn;
        row.addView(Ui.bold(Ui.text(this, done == null ? "•" : done ? "✓" : "!", 18, mark)),
                new LinearLayout.LayoutParams(Ui.dp(this, 24), -2));
        LinearLayout words = Ui.column(this);
        words.addView(Ui.text(this, title, 15, R.color.ink));
        words.addView(Ui.text(this, detail, 13, R.color.muted));
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        if (label != null) row.addView(Ui.button(this, label, done != null, go));
        card.addView(row);
    }

    private void extras(LinearLayout page) {
        LinearLayout card = Ui.card(page, "Extras");
        toggle(card, "Read aloud when locked", "Reads notifications in your earbuds", Prefs.speakWhenLocked(this), on -> {
            Prefs.setSpeakWhenLocked(this, on);
            if (on && ReaderService.instance == null) {
                toast("Allow notification access for TapShade");
                open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            }
        });
        toggle(card, "Quick repeat (experimental)",
                "Tries to skip the 5 second wait between taps. Off while music plays", Prefs.quickRepeat(this), on -> {
            Prefs.setQuickRepeat(this, on);
            if (on && !QuickRepeat.allowed(this)) {
                requestPermissions(new String[] {Manifest.permission.BLUETOOTH_CONNECT}, 2);
            }
        });
    }

    private interface Toggle { void set(boolean on); }

    private void toggle(LinearLayout card, String title, String detail, boolean on, Toggle change) {
        Switch v = new Switch(this);
        v.setText(title);
        v.setTextSize(15);
        v.setTextColor(Ui.color(this, R.color.ink));
        v.setMinHeight(Ui.dp(this, 48));
        v.setChecked(on);
        v.setOnCheckedChangeListener((x, value) -> change.set(value));
        card.addView(v);
        TextView note = Ui.text(this, detail, 13, R.color.muted);
        note.setPadding(0, 0, 0, Ui.dp(this, 8));
        card.addView(note);
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        boolean granted = results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
        if (code == 2 && !granted) Prefs.setQuickRepeat(this, false);
        render();
    }

    private void history(LinearLayout page) {
        LinearLayout card = Ui.card(page, "Recent taps");
        String taps = History.read(this);
        card.addView(Ui.text(this, taps.isEmpty() ? "Nothing yet. Triple tap to try it." : taps, 13, R.color.muted));
        Ui.gap(card, 8);
        card.addView(Ui.button(this, "Refresh", false, this::render));
    }

    /** Package that answers the assistant gesture, or null if Android would ask. */
    private String currentHandler() {
        ResolveInfo found = getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_VOICE_COMMAND), PackageManager.MATCH_DEFAULT_ONLY);
        if (found == null || found.activityInfo.packageName.equals("android")
                || found.activityInfo.name.contains("Resolver")) return null;
        return found.activityInfo.packageName;
    }

    private void openAppInfo(String packageName) {
        open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)));
    }

    private void openAutostart() {
        Intent miui = new Intent().setComponent(new ComponentName("com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"));
        try {
            startActivity(miui);
        } catch (ActivityNotFoundException | SecurityException e) {
            openAppInfo(getPackageName());
        }
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            toast("This phone has no screen for that.");
        }
    }

    private void toast(String text) { Toast.makeText(this, text, Toast.LENGTH_LONG).show(); }
}
