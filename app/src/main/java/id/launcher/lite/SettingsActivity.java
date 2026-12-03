package id.launcher.lite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Pengaturan "Home settings" bergaya Material/Pixel. */
public class SettingsActivity extends Activity {
    private Prefs p;
    private LinearLayout card;
    private TextView gridSummary;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = new Prefs(this);
        int bg = Pal.pageBg(this);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        if (!Pal.night(this)) {
            int f = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) f |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            getWindow().getDecorView().setSystemUiVisibility(f);
        }

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(bg);
        sv.setFillViewport(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 24), Ui.dp(this, 16), Ui.dp(this, 24));
        sv.addView(col);

        TextView title = new TextView(this);
        title.setText(R.string.home_settings);
        title.setTextSize(32);
        title.setTextColor(Pal.text(this));
        title.setPadding(Ui.dp(this, 12), Ui.dp(this, 24), 0, Ui.dp(this, 24));
        col.addView(title);

        card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Pal.container(this), Ui.dp(this, 28)));
        card.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        col.addView(card);

        gridSummary = textRow(R.string.grid, gridText(), v -> pickGrid());
        sw("labels", true, R.string.show_names, 0);
        sw("search", true, R.string.search_bar, 0);
        sw("glance", true, R.string.glance, 0);
        sw("themed", true, R.string.themed, R.string.themed_sum);
        sw("suggest", true, R.string.suggest, 0);
        sw("swipe", true, R.string.swipe, 0);
        textRow(R.string.default_home, getString(R.string.default_home_sum), v -> {
            try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); } catch (Exception ignored) { }
        });
        textRow(R.string.about, getString(R.string.about_sum), null);
        setContentView(sv);
    }

    private String gridText() {
        return p.cols() + " × " + p.rows();
    }

    private void pickGrid() {
        String[] items = new String[Prefs.GRIDS.length];
        for (int i = 0; i < items.length; i++) items[i] = Prefs.GRIDS[i][0] + " × " + Prefs.GRIDS[i][1];
        new AlertDialog.Builder(this).setTitle(R.string.grid)
                .setSingleChoiceItems(items, p.grid(), (d, w) -> {
                    p.setGrid(w);
                    gridSummary.setText(gridText());
                    d.dismiss();
                }).show();
    }

    private LinearLayout baseRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(Ui.dp(this, 64));
        r.setPadding(Ui.dp(this, 24), Ui.dp(this, 8), Ui.dp(this, 24), Ui.dp(this, 8));
        card.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    private TextView[] texts(LinearLayout r, int title, String sum) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        TextView a = new TextView(this);
        a.setText(title);
        a.setTextSize(16);
        a.setTextColor(Pal.text(this));
        TextView s = new TextView(this);
        s.setTextSize(14);
        s.setTextColor(Pal.textVar(this));
        t.addView(a);
        t.addView(s);
        if (sum == null || sum.isEmpty()) s.setVisibility(View.GONE);
        else s.setText(sum);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        return new TextView[]{a, s};
    }

    private TextView textRow(int title, String sum, View.OnClickListener click) {
        LinearLayout r = baseRow();
        TextView[] t = texts(r, title, sum);
        if (click != null) r.setOnClickListener(click);
        return t[1];
    }

    private void sw(String key, boolean def, int title, int sumRes) {
        LinearLayout r = baseRow();
        texts(r, title, sumRes == 0 ? null : getString(sumRes));
        Switch s = new Switch(this);
        s.setChecked(p.bool(key, def));
        s.setOnCheckedChangeListener((v, c) -> p.setBool(key, c));
        r.addView(s);
        r.setOnClickListener(v -> s.toggle());
    }
}
