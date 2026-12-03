package id.launcher.lite;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlarmManager;
import android.app.SearchManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.UserHandle;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.InputType;
import android.util.DisplayMetrics;
import android.util.LruCache;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Launcher bergaya Pixel Launcher (Android 17): home, hotseat, bilah cari, At a Glance, drawer. */
public class MainActivity extends Activity {

    private Prefs prefs;
    private LauncherApps la;
    private PackageManager pm;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final List<App> apps = new ArrayList<>();
    private final Map<String, App> byKey = new HashMap<>();
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(10 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    private int insetT, insetB, imeB, seenVer = -1, screenW, screenH;
    private Root root;
    private LinearLayout home;
    private TextView dateTv, alarmTv;
    private Drawer drawer;
    private float prog;
    private ValueAnimator anim;
    private boolean pendingFocus;
    private PopupWindow popup;

    private final LauncherApps.Callback cb = new LauncherApps.Callback() {
        @Override public void onPackageRemoved(String p, UserHandle u) { cache.evictAll(); reload(); }
        @Override public void onPackageAdded(String p, UserHandle u) { reload(); }
        @Override public void onPackageChanged(String p, UserHandle u) { cache.evictAll(); reload(); }
        @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { reload(); }
        @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { reload(); }
    };

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        la = (LauncherApps) getSystemService(LAUNCHER_APPS_SERVICE);
        pm = getPackageManager();
        DisplayMetrics dm = getResources().getDisplayMetrics();
        screenW = dm.widthPixels;
        screenH = dm.heightPixels;

        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }

        root = new Root(this);
        drawer = new Drawer();
        home = new LinearLayout(this);
        root.addView(home, new FrameLayout.LayoutParams(-1, -1));
        root.addView(drawer, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        root.setOnApplyWindowInsetsListener((v, ins) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                insetT = bars.top;
                insetB = bars.bottom;
                imeB = ins.getInsets(WindowInsets.Type.ime()).bottom;
            } else {
                insetT = ins.getSystemWindowInsetTop();
                insetB = ins.getSystemWindowInsetBottom();
            }
            applyInsets();
            return ins;
        });
        setProgress(0);
        la.registerCallback(cb, ui);
        reload();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try { la.unregisterCallback(cb); } catch (Exception ignored) { }
        io.shutdown();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (prefs.version() != seenVer && !apps.isEmpty()) {
            seenVer = prefs.version();
            cache.evictAll();
            buildHome();
            drawer.refresh();
        }
        updateGlance();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        dismissMenu();
        if (prog > 0.001f) {
            drawer.et.setText("");
            animate(0);
        }
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        screenW = dm.widthPixels;
        screenH = dm.heightPixels;
        cache.evictAll();
        buildHome();
        drawer.refresh();
    }

    @Override
    public void onBackPressed() {
        if (prog > 0.001f) {
            if (drawer.et.length() > 0) drawer.et.setText("");
            else animate(0);
        }
        // di layar utama: tidak melakukan apa-apa (perilaku launcher)
    }

    // ---------------------------------------------------------------- data

    private void reload() {
        io.execute(() -> {
            List<App> n = new ArrayList<>();
            try {
                for (LauncherActivityInfo i : la.getActivityList(null, Process.myUserHandle())) n.add(new App(i));
            } catch (Exception e) {
                return;
            }
            Collections.sort(n, (x, y) -> x.label.compareToIgnoreCase(y.label));
            ui.post(() -> {
                if (isDestroyed()) return;
                apps.clear();
                apps.addAll(n);
                byKey.clear();
                for (App a : n) byKey.put(a.key, a);
                seenVer = prefs.version();
                buildHome();
                drawer.refresh();
            });
        });
    }

    private App byPkg(String pkg) {
        for (App a : apps) if (a.pkg.equals(pkg)) return a;
        return null;
    }

    private App resolveApp(Intent i) {
        try {
            ResolveInfo ri = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri == null || ri.activityInfo == null) return null;
            String p = ri.activityInfo.packageName;
            if ("android".equals(p)) return null;
            return byPkg(p);
        } catch (Exception e) {
            return null;
        }
    }

    private List<String> dockKeys() {
        List<String> l = prefs.list("dock");
        if (l == null) {
            l = new ArrayList<>();
            Intent[] ins = {
                    new Intent(Intent.ACTION_DIAL),
                    new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
                    new Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com")),
                    new Intent(MediaStore.ACTION_IMAGE_CAPTURE)};
            for (Intent i : ins) {
                App a = resolveApp(i);
                if (a != null && !l.contains(a.key)) l.add(a.key);
            }
            prefs.setList("dock", l);
            seenVer = prefs.version();
        }
        return l;
    }

    private List<String> homeKeys() {
        List<String> l = prefs.list("home");
        if (l == null) {
            l = new ArrayList<>();
            List<String> dock = dockKeys();
            String[] cand = {"com.google.android.apps.photos", "com.google.android.youtube",
                    "com.google.android.apps.maps", "com.android.vending", "com.google.android.gm",
                    "com.google.android.calendar", "com.google.android.deskclock", "com.google.android.contacts",
                    "com.google.android.apps.youtube.music", "com.android.settings"};
            for (String p : cand) {
                App a = byPkg(p);
                if (a != null && !dock.contains(a.key) && !l.contains(a.key)) l.add(a.key);
            }
            if (l.isEmpty()) {
                for (App a : apps) {
                    if (l.size() >= 10) break;
                    if (!dock.contains(a.key)) l.add(a.key);
                }
            }
            prefs.setList("home", l);
            seenVer = prefs.version();
        }
        return l;
    }

    // ---------------------------------------------------------------- home

    private int iconPx(int cols) {
        return Math.min(Ui.dp(this, 58), Math.round(screenW / (float) cols * 0.62f));
    }

    private AppView cell(App a, int px, boolean label, int color, boolean shadow, boolean onHome) {
        AppView v = new AppView(this);
        v.set(a, px, label, color, shadow);
        bindIcon(v, a, px);
        v.setOnClickListener(x -> launch(a, v));
        v.setOnLongClickListener(x -> {
            menu(a, v, onHome);
            return true;
        });
        return v;
    }

    private void bindIcon(AppView v, App a, int px) {
        boolean themed = prefs.bool("themed", true);
        String k = a.key + "|" + px + "|" + themed + "|" + Pal.night(this);
        Bitmap b = cache.get(k);
        v.setBitmap(b, k);
        if (b != null) return;
        io.execute(() -> {
            Bitmap nb;
            try {
                nb = IconMaker.make(this, a.info, px, themed);
            } catch (Throwable t) {
                return;
            }
            cache.put(k, nb);
            ui.post(() -> {
                if (k.equals(v.key)) v.setBitmap(nb, k);
            });
        });
    }

    private void buildHome() {
        int cols = prefs.cols(), rows = prefs.rows();
        home.removeAllViews();
        home.setOrientation(LinearLayout.VERTICAL);
        boolean labels = prefs.bool("labels", true);
        int px = iconPx(cols);

        if (prefs.bool("glance", true)) {
            LinearLayout g = new LinearLayout(this);
            g.setOrientation(LinearLayout.VERTICAL);
            g.setPadding(Ui.dp(this, 28), Ui.dp(this, 16), Ui.dp(this, 28), Ui.dp(this, 8));
            dateTv = new TextView(this);
            dateTv.setTextColor(Color.WHITE);
            dateTv.setTextSize(28);
            dateTv.setShadowLayer(Ui.dp(this, 3), 0, Ui.dp(this, 1), 0x80000000);
            dateTv.setOnClickListener(v -> openCalendar());
            alarmTv = new TextView(this);
            alarmTv.setTextColor(Color.WHITE);
            alarmTv.setTextSize(14);
            alarmTv.setShadowLayer(Ui.dp(this, 3), 0, Ui.dp(this, 1), 0x80000000);
            alarmTv.setOnClickListener(v -> {
                try { startActivity(new Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
                catch (Exception ignored) { }
            });
            g.addView(dateTv);
            g.addView(alarmTv);
            home.addView(g, new LinearLayout.LayoutParams(-1, -2));
        } else {
            dateTv = null;
            alarmTv = null;
        }

        HomeGrid grid = new HomeGrid(this, cols, rows);
        for (String k : homeKeys()) {
            App a = byKey.get(k);
            if (a == null) continue;
            if (grid.getChildCount() >= cols * rows) break;
            grid.addView(cell(a, px, labels, Color.WHITE, true, true));
        }
        grid.setOnLongClickListener(null);
        home.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setWeightSum(4);
        int dpx = Math.min(Ui.dp(this, 58), Math.round(screenW / 4f * 0.62f));
        for (String k : dockKeys()) {
            App a = byKey.get(k);
            if (a == null) continue;
            dock.addView(cell(a, dpx, false, Color.WHITE, true, false), new LinearLayout.LayoutParams(0, -1, 1f));
        }
        home.addView(dock, new LinearLayout.LayoutParams(-1, Ui.dp(this, 84)));

        if (prefs.bool("search", true)) {
            SearchBarView sb = new SearchBarView(this, getString(R.string.search_ph));
            sb.setOnClickListener(v -> {
                if (sb.micHit()) voice();
                else openDrawer(true);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 56));
            lp.setMargins(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), 0);
            home.addView(sb, lp);
        }
        applyInsets();
        updateGlance();
    }

    private void applyInsets() {
        home.setPadding(0, insetT, 0, insetB + Ui.dp(this, 12));
        drawer.setPadding(0, insetT, 0, Math.max(insetB, imeB) + Ui.dp(this, 12));
    }

    private void updateGlance() {
        if (dateTv == null) return;
        String pat = android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEMMMd");
        dateTv.setText(new java.text.SimpleDateFormat(pat, Locale.getDefault()).format(new Date()));
        String al = null;
        try {
            AlarmManager.AlarmClockInfo ai = ((AlarmManager) getSystemService(ALARM_SERVICE)).getNextAlarmClock();
            if (ai != null) {
                al = getString(R.string.alarm_fmt, android.text.format.DateFormat.getTimeFormat(this)
                        .format(new Date(ai.getTriggerTime())));
            }
        } catch (Exception ignored) { }
        alarmTv.setText(al == null ? "" : al);
        alarmTv.setVisibility(al == null ? View.GONE : View.VISIBLE);
    }

    // ---------------------------------------------------------------- actions

    private void launch(App a, View v) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(a.cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            Bundle o = ActivityOptions.makeScaleUpAnimation(v, 0, 0, v.getWidth(), v.getHeight()).toBundle();
            startActivity(i, o);
            prefs.use(a.key);
            if (prog > 0.001f) ui.postDelayed(() -> {
                drawer.reset();
                setProgress(0);
            }, 400);
        } catch (Exception e) {
            Toast.makeText(this, e.getClass().getSimpleName(), Toast.LENGTH_SHORT).show();
        }
    }

    private void voice() {
        try {
            startActivity(new Intent(Intent.ACTION_VOICE_COMMAND).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            Toast.makeText(this, R.string.voice_fail, Toast.LENGTH_SHORT).show();
        }
    }

    private void openCalendar() {
        try {
            startActivity(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) { }
    }

    private void expandShade() {
        try {
            Object sb = getSystemService("statusbar");
            Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(sb);
        } catch (Throwable ignored) { }
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    private void wallpaper() {
        try {
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), getString(R.string.wallpaper)));
        } catch (Exception ignored) { }
    }

    // ---------------------------------------------------------------- drawer animation

    private float height() { return root.getHeight() > 0 ? root.getHeight() : screenH; }

    private void setProgress(float p) {
        prog = Math.max(0f, Math.min(1f, p));
        drawer.setTranslationY((1f - prog) * height());
        drawer.setVisibility(prog <= 0.001f ? View.GONE : View.VISIBLE);
        home.setAlpha(1f - Math.min(1f, prog * 1.3f));
        if (Build.VERSION.SDK_INT >= 31) {
            try { getWindow().setBackgroundBlurRadius(Math.round(prog * Ui.dp(this, 40))); }
            catch (Throwable ignored) { }
        }
    }

    private void openDrawer(boolean focus) {
        pendingFocus = focus;
        animate(1);
    }

    private void animate(float to) {
        if (anim != null) anim.cancel();
        ValueAnimator a = ValueAnimator.ofFloat(prog, to);
        a.setDuration(Math.round(260 * Math.abs(to - prog)) + 90);
        a.setInterpolator(new DecelerateInterpolator(1.6f));
        a.addUpdateListener(x -> setProgress((Float) x.getAnimatedValue()));
        final boolean[] cancelled = {false};
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationCancel(Animator an) { cancelled[0] = true; }
            @Override public void onAnimationEnd(Animator an) {
                if (cancelled[0]) return;
                setProgress(to);
                if (to == 0f) drawer.reset();
                else if (pendingFocus) {
                    pendingFocus = false;
                    drawer.et.requestFocus();
                    ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(drawer.et, 0);
                }
            }
        });
        anim = a;
        a.start();
    }

    // ---------------------------------------------------------------- long-press menu

    private void dismissMenu() {
        if (popup != null) {
            popup.dismiss();
            popup = null;
        }
    }

    private TextView row(String text, Drawable icon, Runnable r) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(14);
        t.setTextColor(Pal.text(this));
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(Ui.dp(this, 48));
        t.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 20), 0);
        if (icon != null) {
            icon.setBounds(0, 0, Ui.dp(this, 24), Ui.dp(this, 24));
            t.setCompoundDrawables(icon, null, null, null);
            t.setCompoundDrawablePadding(Ui.dp(this, 12));
        }
        android.util.TypedValue tv = new android.util.TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true)) {
            t.setBackgroundResource(tv.resourceId);
        }
        t.setOnClickListener(v -> {
            dismissMenu();
            r.run();
        });
        return t;
    }

    private LinearLayout box() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setBackground(Ui.round(Pal.container(this), Ui.dp(this, 22)));
        b.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        return b;
    }

    private void showMenu(LinearLayout box, int ax, int ay, int aw, int ah) {
        dismissMenu();
        PopupWindow p = new PopupWindow(box, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        p.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        p.setOutsideTouchable(true);
        p.setElevation(Ui.dp(this, 8));
        box.measure(View.MeasureSpec.makeMeasureSpec(Ui.dp(this, 280), View.MeasureSpec.AT_MOST),
                View.MeasureSpec.UNSPECIFIED);
        int w = box.getMeasuredWidth(), h = box.getMeasuredHeight();
        int x = Math.max(Ui.dp(this, 8), Math.min(ax + aw / 2 - w / 2, screenW - w - Ui.dp(this, 8)));
        int y = ay - h - Ui.dp(this, 4);
        if (y < insetT + Ui.dp(this, 8)) y = ay + ah + Ui.dp(this, 4);
        popup = p;
        p.showAtLocation(root, Gravity.TOP | Gravity.START, x, y);
    }

    private List<ShortcutInfo> shortcuts(App a) {
        List<ShortcutInfo> out = new ArrayList<>();
        if (Build.VERSION.SDK_INT < 25) return out;
        try {
            LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery().setPackage(a.pkg)
                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                            | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                            | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
            List<ShortcutInfo> l = la.getShortcuts(q, Process.myUserHandle());
            if (l != null) {
                for (ShortcutInfo s : l) {
                    if (out.size() >= 4) break;
                    if (s.isEnabled() && (s.getActivity() == null || s.getActivity().equals(a.cn))) out.add(s);
                }
            }
        } catch (Throwable ignored) { }
        return out;
    }

    private void menu(App a, View anchor, boolean onHome) {
        LinearLayout b = box();
        for (ShortcutInfo s : shortcuts(a)) {
            Drawable ic = null;
            try { ic = la.getShortcutIconDrawable(s, 0); } catch (Throwable ignored) { }
            CharSequence l = s.getShortLabel();
            b.addView(row(l == null ? "" : l.toString(), ic, () -> {
                try { la.startShortcut(s, null, null); } catch (Throwable ignored) { }
            }));
        }
        b.addView(row(getString(R.string.app_info), null, () -> {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", a.pkg, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) { }
        }));
        boolean inHome = homeKeys().contains(a.key) || dockKeys().contains(a.key);
        if (onHome) {
            b.addView(row(getString(R.string.remove_home), null, () -> removeHome(a)));
        } else if (!inHome) {
            b.addView(row(getString(R.string.add_home), null, () -> addHome(a)));
        }
        if (!a.system) {
            b.addView(row(getString(R.string.uninstall), null, () -> {
                try {
                    startActivity(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", a.pkg, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Exception ignored) { }
            }));
        }
        int[] loc = new int[2];
        anchor.getLocationOnScreen(loc);
        showMenu(b, loc[0], loc[1], anchor.getWidth(), anchor.getHeight());
    }

    private void emptyMenu(int x, int y) {
        LinearLayout b = box();
        b.addView(row(getString(R.string.wallpaper), null, this::wallpaper));
        b.addView(row(getString(R.string.home_settings), null, this::openSettings));
        showMenu(b, x, y, 0, 0);
    }

    private void addHome(App a) {
        List<String> l = new ArrayList<>(homeKeys());
        if (l.size() >= prefs.cols() * prefs.rows()) {
            Toast.makeText(this, R.string.home_full, Toast.LENGTH_SHORT).show();
            return;
        }
        l.add(a.key);
        prefs.setList("home", l);
        seenVer = prefs.version();
        buildHome();
    }

    private void removeHome(App a) {
        List<String> l = new ArrayList<>(homeKeys());
        l.remove(a.key);
        prefs.setList("home", l);
        List<String> d = new ArrayList<>(dockKeys());
        if (d.remove(a.key)) prefs.setList("dock", d);
        seenVer = prefs.version();
        buildHome();
    }

    // ---------------------------------------------------------------- root: swipe up / swipe down / long-press

    private final class Root extends FrameLayout {
        private float x0, y0;
        private int mode; // 0 none, 1 atas (drawer), 2 bawah (notif)
        private VelocityTracker vt;
        private final int slop = ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
        private final Runnable lp = new Runnable() {
            @Override public void run() {
                if (mode == 0) emptyMenu(Math.round(x0), Math.round(y0));
            }
        };

        Root(Context c) { super(c); }

        private void begin(MotionEvent e) {
            x0 = e.getX();
            y0 = e.getY();
            mode = 0;
            if (vt != null) vt.recycle();
            vt = VelocityTracker.obtain();
            vt.addMovement(e);
        }

        private boolean consider(MotionEvent e) {
            if (vt != null) vt.addMovement(e);
            if (mode != 0) return true;
            float dy = e.getY() - y0, dx = e.getX() - x0;
            if (Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx)) {
                mode = dy < 0 ? 1 : 2;
                removeCallbacks(lp);
                if (mode == 1) y0 = e.getY();
                return true;
            }
            if (Math.hypot(dx, dy) > slop) removeCallbacks(lp);
            return false;
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            if (prog > 0.001f) return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: begin(e); return false;
                case MotionEvent.ACTION_MOVE: return consider(e);
                default: return false;
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    begin(e);
                    postDelayed(lp, ViewConfiguration.getLongPressTimeout());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    consider(e);
                    if (mode == 1) setProgress((y0 - e.getY()) / (height() * 0.7f));
                    return true;
                case MotionEvent.ACTION_UP:
                    removeCallbacks(lp);
                    if (vt != null) vt.addMovement(e);
                    if (mode == 1) {
                        vt.computeCurrentVelocity(1000);
                        float vy = vt.getYVelocity();
                        animate(vy < -900 || (prog > 0.25f && vy < 900) ? 1 : 0);
                    } else if (mode == 2 && prefs.bool("swipe", true) && e.getY() - y0 > Ui.dp(getContext(), 64)) {
                        expandShade();
                    }
                    mode = 0;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    removeCallbacks(lp);
                    if (mode == 1) animate(prog > 0.5f ? 1 : 0);
                    mode = 0;
                    return true;
                default:
                    return true;
            }
        }
    }

    // ---------------------------------------------------------------- app drawer

    private final class Drawer extends LinearLayout {
        final GridView gv;
        final LinearLayout sug;
        final LinearLayout bar;
        final EditText et;
        final List<App> shown = new ArrayList<>();
        private float y0, x0, startY;
        private boolean dragging;
        private VelocityTracker vt;
        private final int slop = ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();

        private final BaseAdapter ad = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int i) { return shown.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View cv, ViewGroup parent) {
                App a = shown.get(i);
                int cols = prefs.cols();
                AppView v = cell(a, iconPx(cols), true, Pal.text(MainActivity.this), false, false);
                v.setLayoutParams(new AbsListView.LayoutParams(-1, Ui.dp(MainActivity.this, 100)));
                return v;
            }
        };

        Drawer() {
            super(MainActivity.this);
            Context c = MainActivity.this;
            setOrientation(VERTICAL);
            setClickable(true);
            setVisibility(GONE);

            sug = new LinearLayout(c);
            sug.setOrientation(HORIZONTAL);
            addView(sug, new LayoutParams(-1, -2));

            gv = new GridView(c);
            gv.setVerticalScrollBarEnabled(false);
            gv.setSelector(new ColorDrawable(Color.TRANSPARENT));
            gv.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
            gv.setOverScrollMode(OVER_SCROLL_NEVER);
            gv.setFastScrollEnabled(true);
            gv.setClipToPadding(false);
            gv.setAdapter(ad);
            addView(gv, new LayoutParams(-1, 0, 1f));

            bar = new LinearLayout(c);
            bar.setOrientation(HORIZONTAL);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setPadding(Ui.dp(c, 20), 0, Ui.dp(c, 20), 0);
            Ui.Glyph g = new Ui.Glyph(c, Ui.MAG, Pal.text(c));
            bar.addView(g, new LayoutParams(Ui.dp(c, 24), Ui.dp(c, 24)));
            et = new EditText(c);
            et.setBackground(null);
            et.setHint(R.string.search_hint);
            et.setTextSize(16);
            et.setSingleLine(true);
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            et.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
            et.setPadding(Ui.dp(c, 16), 0, 0, 0);
            bar.addView(et, new LayoutParams(0, -1, 1f));
            LayoutParams lp = new LayoutParams(-1, Ui.dp(c, 56));
            lp.setMargins(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), 0);
            addView(bar, lp);

            et.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c2) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c2) { }
                @Override public void afterTextChanged(Editable s) { filter(); }
            });
            et.setOnEditorActionListener((v, id, ev) -> {
                if (id != EditorInfo.IME_ACTION_SEARCH) return false;
                String q = et.getText().toString().trim();
                if (!shown.isEmpty()) {
                    launch(shown.get(0), gv);
                } else if (!q.isEmpty()) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://www.google.com/search?q=" + Uri.encode(q)))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (Exception ignored) { }
                }
                return true;
            });
        }

        void refresh() {
            Context c = MainActivity.this;
            int cols = prefs.cols();
            setBackgroundColor(Pal.drawerBg(c));
            bar.setBackground(Ui.round(Pal.container(c), Ui.dp(c, 28)));
            et.setTextColor(Pal.text(c));
            et.setHintTextColor(Pal.textVar(c));
            gv.setNumColumns(cols);
            gv.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));

            sug.removeAllViews();
            sug.setWeightSum(cols);
            if (prefs.bool("suggest", true)) {
                List<App> top = new ArrayList<>(apps);
                Collections.sort(top, (x, y) -> prefs.uses(y.key) - prefs.uses(x.key));
                int px = iconPx(cols);
                for (App a : top) {
                    if (sug.getChildCount() >= cols || prefs.uses(a.key) <= 0) break;
                    sug.addView(cell(a, px, true, Pal.text(c), false, false),
                            new LayoutParams(0, Ui.dp(c, 96), 1f));
                }
            }
            filter();
        }

        void filter() {
            String q = et.getText().toString().trim().toLowerCase();
            shown.clear();
            for (App a : apps) if (q.isEmpty() || a.label.toLowerCase().contains(q)) shown.add(a);
            ad.notifyDataSetChanged();
            sug.setVisibility(q.isEmpty() && sug.getChildCount() > 0 ? VISIBLE : GONE);
        }

        void reset() {
            et.setText("");
            et.clearFocus();
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(et.getWindowToken(), 0);
            gv.setSelection(0);
        }

        private boolean atTop() {
            if (gv.getChildCount() == 0) return true;
            return gv.getFirstVisiblePosition() == 0 && gv.getChildAt(0).getTop() >= gv.getPaddingTop();
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    x0 = e.getRawX();
                    y0 = e.getRawY();
                    dragging = false;
                    if (vt != null) vt.recycle();
                    vt = VelocityTracker.obtain();
                    vt.addMovement(e);
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (vt != null) vt.addMovement(e);
                    float dy = e.getRawY() - y0;
                    if (!dragging && dy > slop && dy > Math.abs(e.getRawX() - x0) && atTop()) {
                        dragging = true;
                        startY = e.getRawY();
                        if (anim != null) anim.cancel();
                        return true;
                    }
                    break;
                default:
                    break;
            }
            return false;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (!dragging) return true;
            if (vt != null) vt.addMovement(e);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_MOVE:
                    setProgress(1f - (e.getRawY() - startY) / (height() * 0.7f));
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    vt.computeCurrentVelocity(1000);
                    float vy = vt.getYVelocity();
                    boolean close = vy > 900 || (prog < 0.75f && vy > -900);
                    dragging = false;
                    animate(close ? 0 : 1);
                    break;
                default:
                    break;
            }
            return true;
        }
    }
}
