package id.launcher.lite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final class AppItem {
        final String label, labelLower, pkg;
        final ComponentName cn;
        final ResolveInfo info;
        AppItem(String label, ResolveInfo ri) {
            this.label = label;
            this.labelLower = label.toLowerCase(Locale.getDefault());
            this.info = ri;
            this.pkg = ri.activityInfo.packageName;
            this.cn = new ComponentName(pkg, ri.activityInfo.name);
        }
    }

    private final List<AppItem> all = new ArrayList<>();
    private final List<AppItem> shown = new ArrayList<>();
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final LruCache<String, Drawable> icons = new LruCache<>(120);

    private PackageManager pm;
    private GridView grid;
    private EditText search;
    private Adapter adapter;
    private int iconPx;

    private final Runnable reloadTask = this::reload;

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            ui.removeCallbacks(reloadTask);
            ui.postDelayed(reloadTask, 500);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pm = getPackageManager();
        iconPx = dp(48);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(12), dp(8), dp(12), 0);

        search = new EditText(this);
        search.setHint("Cari aplikasi…");
        search.setHintTextColor(0x99FFFFFF);
        search.setTextColor(Color.WHITE);
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_GO);
        search.setPadding(dp(16), dp(10), dp(16), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x55000000);
        bg.setCornerRadius(dp(24));
        search.setBackground(bg);
        root.addView(search, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        grid = new GridView(this);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(80));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setVerticalScrollBarEnabled(false);
        grid.setSelector(new ColorDrawable(0x33FFFFFF));
        grid.setClipToPadding(false);
        grid.setPadding(0, dp(8), 0, dp(16));
        adapter = new Adapter();
        grid.setAdapter(adapter);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        gp.topMargin = dp(8);
        root.addView(grid, gp);
        setContentView(root);

        grid.setOnItemClickListener((p, v, pos, id) -> launch(shown.get(pos)));
        grid.setOnItemLongClickListener((p, v, pos, id) -> { showMenu(shown.get(pos)); return true; });

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) { applyFilter(); }
        });
        search.setOnEditorActionListener((v, action, ev) -> {
            if (!shown.isEmpty()) launch(shown.get(0));
            return true;
        });

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgReceiver, f);

        reload();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // tombol Home ditekan: reset pencarian & scroll ke atas
        search.setText("");
        search.clearFocus();
        hideKeyboard();
        grid.smoothScrollToPosition(0);
    }

    @Override
    public void onBackPressed() {
        if (search.length() > 0) search.setText("");
        // launcher tidak keluar saat Back
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(pkgReceiver);
        ui.removeCallbacksAndMessages(null);
        io.shutdownNow();
    }

    private void reload() {
        io.execute(() -> {
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> list = pm.queryIntentActivities(q, 0);
            List<AppItem> out = new ArrayList<>(list.size());
            for (ResolveInfo ri : list) {
                if (getPackageName().equals(ri.activityInfo.packageName)) continue;
                out.add(new AppItem(String.valueOf(ri.loadLabel(pm)), ri));
            }
            final Collator col = Collator.getInstance();
            Collections.sort(out, (a, c) -> col.compare(a.label, c.label));
            ui.post(() -> {
                all.clear();
                all.addAll(out);
                icons.evictAll();
                applyFilter();
            });
        });
    }

    private void applyFilter() {
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        shown.clear();
        for (AppItem a : all) if (q.isEmpty() || a.labelLower.contains(q)) shown.add(a);
        adapter.notifyDataSetChanged();
    }

    private void launch(AppItem a) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(a.cn)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
            search.setText("");
            hideKeyboard();
        } catch (Exception e) {
            Toast.makeText(this, "Tidak bisa membuka " + a.label, Toast.LENGTH_SHORT).show();
        }
    }

    private void showMenu(final AppItem a) {
        new AlertDialog.Builder(this)
                .setTitle(a.label)
                .setItems(new CharSequence[]{"Info aplikasi", "Copot pemasangan"}, (d, which) -> {
                    Uri u = Uri.parse("package:" + a.pkg);
                    if (which == 0) {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, u));
                    } else {
                        startActivity(new Intent(Intent.ACTION_DELETE, u));
                    }
                }).show();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    private void setIcon(TextView t, Drawable d) {
        if (d == null) d = new ColorDrawable(0);
        d.setBounds(0, 0, iconPx, iconPx);
        t.setCompoundDrawables(null, d, null, null);
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int p) { return shown.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int pos, View v, ViewGroup parent) {
            final TextView t;
            if (v == null) {
                t = new TextView(MainActivity.this);
                t.setGravity(Gravity.CENTER_HORIZONTAL);
                t.setTextColor(Color.WHITE);
                t.setTextSize(12);
                t.setMaxLines(1);
                t.setEllipsize(TextUtils.TruncateAt.END);
                t.setShadowLayer(3f, 0f, 1f, Color.BLACK);
                t.setPadding(dp(4), dp(10), dp(4), dp(10));
                t.setCompoundDrawablePadding(dp(6));
            } else {
                t = (TextView) v;
            }
            final AppItem a = shown.get(pos);
            final String key = a.cn.flattenToString();
            t.setText(a.label);
            t.setTag(key);
            Drawable cached = icons.get(key);
            if (cached != null) {
                setIcon(t, cached);
            } else {
                setIcon(t, null);
                io.execute(() -> {
                    Drawable d = a.info.loadIcon(pm);
                    icons.put(key, d);
                    ui.post(() -> { if (key.equals(t.getTag())) setIcon(t, d); });
                });
            }
            return t;
        }
    }
}
