package app.tapshade;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/** A sheet of actions at the bottom of the screen, within thumb reach. */
public class MenuActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        root.setOnClickListener(v -> finish());
        LinearLayout sheet = Ui.column(this);
        sheet.setClickable(true);
        sheet.setBackground(Ui.shape(this, R.color.card, 24));
        int p = Ui.dp(this, 12);
        sheet.setPadding(p, p, p, p);
        for (Action action : Action.values()) {
            if (action == Action.MENU) continue;
            sheet.addView(Ui.actionRow(this, action, false, () -> {
                Actions.run(this, action, "menu");
                finish();
                overridePendingTransition(0, 0);
            }));
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        lp.setMargins(p, p, p, p);
        root.addView(sheet, lp);
        root.setFitsSystemWindows(true);
        setContentView(root);
    }
}
