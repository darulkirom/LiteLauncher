package id.launcher.lite;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextPaint;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity implements Host {

    private static final class MI {
        final String t;
        final boolean danger;
        final Runnable r;
        MI(String t, boolean danger, Runnable r) { this.t = t; this.danger = danger; this.r = r; }
    }

    private Prefs prefs;
    private PackageManager pm;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final List<App> apps = new ArrayList<>();
    private final Map<String, App> byKey = new HashMap<>();
    private final Map<String, List<View>> pending = new HashMap<>();
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private Typeface font;

    private FrameLayout root, overlay;
    private Pager pager;
    private DockView dock;
    private PillView pill;
    private DotsView dots;
    private Geo g;
    private int insTop = -1, insBottom, curPage, libIndex = -1, pageCount, kb;
    private long appliedVer = -1;
    private boolean overlayOpen, libMode;
    private float touchX, touchY;
    private EditText searchField;
    private LinearLayout results;
    private List<App> lastResults = new ArrayList<>();

    private final Runnable reloadTask = new Runnable() {
        @Override public void run() { reload(); }
    };

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            ui.removeCallbacks(reloadTask);
            ui.postDelayed(reloadTask, 600);
        }
    };

    // ------------------------------------------------------------ lifecycle

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        pm = getPackageManager();
        try {
            font = Typeface.createFromAsset(getAssets(), "fonts/Inter-Medium.ttf");
        } catch (Exception e) {
            font = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        }

        Window w = getWindow();
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
        } else {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }

        root = new FrameLayout(this);
        overlay = new FrameLayout(this);
        overlay.setVisibility(View.GONE);
        overlay.setClickable(true);
        setContentView(root);

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets ins) {
                int t, bt;
                if (Build.VERSION.SDK_INT >= 30) {
                    Insets i = ins.getInsets(WindowInsets.Type.systemBars()
                            | WindowInsets.Type.displayCutout());
                    t = i.top;
                    bt = i.bottom;
                } else {
                    t = ins.getSystemWindowInsetTop();
                    bt = ins.getSystemWindowInsetBottom();
                }
                if (t != insTop || bt != insBottom) {
                    insTop = t;
                    insBottom = bt;
                    rebuild();
                }
                return ins;
            }
        });

        root.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() {
                if (!overlayOpen) return;
                Rect r = new Rect();
                root.getWindowVisibleDisplayFrame(r);
                int sh = root.getRootView().getHeight();
                int k2 = sh - r.bottom;
                if (k2 < sh * 0.15f) k2 = 0;
                if (k2 != kb) {
                    kb = k2;
                    overlay.setPadding(0, 0, 0, kb);
                }
            }
        });

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgReceiver, f);

        root.requestApplyInsets();
        reload();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (g != null && prefs.version() != appliedVer) rebuild();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (overlayOpen) closeOverlay(true);
        else if (pager != null && pager.page() != 0) pager.setPage(0, true);
    }

    @Override
    public void onBackPressed() {
        if (overlayOpen) closeOverlay(true);
        else if (pager != null && pager.page() != 0) pager.setPage(0, true);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(pkgReceiver);
        ui.removeCallbacksAndMessages(null);
        io.shutdownNow();
    }

    // ------------------------------------------------------------ data

    private void reload() {
        io.execute(new Runnable() {
            @Override public void run() {
                Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> list = pm.queryIntentActivities(q, 0);
                final List<App> out = new ArrayList<>(list.size());
                for (ResolveInfo ri : list) {
                    if (getPackageName().equals(ri.activityInfo.packageName)) continue;
                    ApplicationInfo ai = ri.activityInfo.applicationInfo;
                    int cat = -1;
                    if (Build.VERSION.SDK_INT >= 26) cat = ai.category;
                    long inst = 0;
                    try {
                        inst = pm.getPackageInfo(ri.activityInfo.packageName, 0).firstInstallTime;
                    } catch (Exception ignored) { }
                    boolean sys = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                    out.add(new App(String.valueOf(ri.loadLabel(pm)), ri, cat, inst, sys));
                }
                final Collator col = Collator.getInstance();
                Collections.sort(out, new java.util.Comparator<App>() {
                    @Override public int compare(App a, App b) { return col.compare(a.label, b.label); }
                });
                ui.post(new Runnable() {
                    @Override public void run() {
                        apps.clear();
                        apps.addAll(out);
                        byKey.clear();
                        for (App a : apps) byKey.put(a.key, a);
                        cache.evictAll();
                        handleNew();
                        rebuild();
                    }
                });
            }
        });
    }

    /** App yang baru terpasang -> sembunyikan dari Home jika setting "Hanya Library" aktif. */
    private void handleNew() {
        Set<String> known = new HashSet<>(prefs.list("known"));
        boolean first = known.isEmpty();
        List<String> hidden = prefs.list("hidden");
        boolean changed = false;
        for (App a : apps) {
            if (!known.contains(a.key)) {
                if (!first && prefs.newToLibrary() && !hidden.contains(a.key)) {
                    hidden.add(a.key);
                    changed = true;
                }
                known.add(a.key);
            }
        }
        prefs.putList("known", new ArrayList<>(known));
        if (changed) prefs.putList("hidden", hidden);
    }

    private List<String> defaultDock() {
        List<String> out = new ArrayList<>();
        Intent[] ins = {
                new Intent(Intent.ACTION_DIAL),
                new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
                new Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com")),
                new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        };
        for (Intent i : ins) {
            try {
                ResolveInfo r = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
                if (r == null || r.activityInfo == null) continue;
                String pkg = r.activityInfo.packageName;
                for (App a : apps) {
                    if (a.pkg.equals(pkg)) {
                        if (!out.contains(a.key)) out.add(a.key);
                        break;
                    }
                }
            } catch (Exception ignored) { }
        }
        return out;
    }

    private List<String> dockList() {
        List<String> l = prefs.list("dock");
        if (!prefs.getBool("dockInit", false) && !apps.isEmpty()) {
            l = defaultDock();
            prefs.putList("dock", l);
            prefs.putBool("dockInit", true);
        }
        Iterator<String> it = l.iterator();
        while (it.hasNext()) if (!byKey.containsKey(it.next())) it.remove();
        while (l.size() > prefs.dockSlots()) l.remove(l.size() - 1);
        return l;
    }

    // ------------------------------------------------------------ Host

    @Override public Typeface font() { return font; }

    @Override
    public Bitmap icon(final App a, final int px, View req) {
        final boolean ios = prefs.iosIcons();
        final boolean sys = prefs.getBool("sysIcons", true);
        final String key = a.key + "@" + px + (ios ? "i" : "o") + (sys ? "s" : "n");
        Bitmap b = cache.get(key);
        if (b != null) return b;
        List<View> waiters = pending.get(key);
        if (waiters == null) {
            waiters = new ArrayList<>();
            pending.put(key, waiters);
            if (req != null) waiters.add(req);
            io.execute(new Runnable() {
                @Override public void run() {
                    try {
                        Bitmap nb = IconMaker.make(pm, getAssets(), a.info, px, ios, sys);
                        cache.put(key, nb);
                    } catch (Throwable ignored) { }
                    ui.post(new Runnable() {
                        @Override public void run() {
                            List<View> l = pending.remove(key);
                            if (l != null) for (View v : l) v.invalidate();
                        }
                    });
                }
            });
        } else if (req != null && !waiters.contains(req)) {
            waiters.add(req);
        }
        return null;
    }

    @Override
    public void open(App a, View src) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(a.cn)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            Bundle o = null;
            if (prefs.anim() && src != null && src.getWidth() > 0) {
                if (src instanceof AppCell) {
                    int s = ((AppCell) src).iconSize();
                    o = ActivityOptions.makeScaleUpAnimation(src, (src.getWidth() - s) / 2, 0, s, s).toBundle();
                } else {
                    o = ActivityOptions.makeScaleUpAnimation(src, 0, 0, src.getWidth(), src.getHeight()).toBundle();
                }
            }
            startActivity(i, o);
            if (overlayOpen) closeOverlay(false);
        } catch (Exception e) {
            Toast.makeText(this, "Tidak bisa membuka " + a.label, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void menu(final App a, View src, boolean fromLibrary) {
        final List<String> dk = dockList();
        final List<String> hd = prefs.list("hidden");
        List<MI> it = new ArrayList<>();

        if (dk.contains(a.key)) {
            it.add(new MI("Hapus dari Dock", false, new Runnable() {
                @Override public void run() { dk.remove(a.key); prefs.putList("dock", dk); rebuild(); }
            }));
        } else if (dk.size() < prefs.dockSlots()) {
            it.add(new MI("Tambah ke Dock", false, new Runnable() {
                @Override public void run() { dk.add(a.key); prefs.putList("dock", dk); rebuild(); }
            }));
        }
        if (hd.contains(a.key)) {
            it.add(new MI("Tambah ke Layar Utama", false, new Runnable() {
                @Override public void run() { hd.remove(a.key); prefs.putList("hidden", hd); rebuild(); }
            }));
        } else if (!dk.contains(a.key)) {
            it.add(new MI("Hapus dari Layar Utama", false, new Runnable() {
                @Override public void run() { hd.add(a.key); prefs.putList("hidden", hd); rebuild(); }
            }));
        }
        it.add(new MI("Info App", false, new Runnable() {
            @Override public void run() {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + a.pkg)));
            }
        }));
        if (!a.system) {
            it.add(new MI("Hapus App", true, new Runnable() {
                @Override public void run() {
                    startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg)));
                }
            }));
        }

        int[] loc = new int[2];
        src.getLocationInWindow(loc);
        int cx = loc[0] + src.getWidth() / 2;
        int top = loc[1];
        int bottom;
        App lift = null;
        if (src instanceof AppCell) {
            lift = a;
            bottom = top + ((AppCell) src).iconSize();
        } else {
            bottom = loc[1] + src.getHeight();
        }
        showMenu(cx, top, bottom, lift, it);
    }

    @Override
    public void openSearch(boolean lib) {
        libMode = lib;
        boolean dk = dark();
        startOverlay(blurOk() ? (dk ? 0xA0000000 : 0xB0F2F2F7) : (dk ? 0xF2101012 : 0xF2F2F2F7));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), insTop + dp(10), dp(16), 0);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        searchField = new EditText(this);
        searchField.setHint(lib ? "Perpustakaan App" : "Cari");
        searchField.setHintTextColor(dk ? 0x99FFFFFF : 0x99000000);
        searchField.setTextColor(dk ? Color.WHITE : Color.BLACK);
        searchField.setTextSize(TypedValue.COMPLEX_UNIT_PX, 17 * g.k);
        searchField.setTypeface(font);
        searchField.setSingleLine(true);
        searchField.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchField.setPadding(dp(14), 0, dp(14), 0);
        searchField.setBackground(Ui.glass(dp(12), dk ? 0x33FFFFFF : 0x1F000000, 0, 0));
        bar.addView(searchField, new LinearLayout.LayoutParams(0, dp(40), 1f));

        TextView cancel = tv("Batal", 17, 0xFF0A84FF, false);
        cancel.setPadding(dp(14), dp(8), 0, dp(8));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeOverlay(true); }
        });
        bar.addView(cancel);
        col.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        results.setPadding(0, dp(8), 0, dp(24));
        sv.addView(results);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        sp.topMargin = dp(12);
        col.addView(sv, sp);
        overlay.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        searchField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) { renderResults(e.toString()); }
        });
        searchField.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int id, android.view.KeyEvent ev) {
                if (!lastResults.isEmpty()) open(lastResults.get(0), null);
                return true;
            }
        });
        renderResults("");
        searchField.requestFocus();
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null && searchField != null) imm.showSoftInput(searchField, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 120);
    }

    @Override
    public void openCategory(String title, List<App> list) {
        boolean dk = dark();
        startOverlay(dk ? 0x66000000 : 0x40000000);
        View scrim = new View(this);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeOverlay(true); }
        });
        overlay.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        int sw = g.w - dp(32);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(Ui.glass(dp(32), dk ? 0xF01C1C1E : 0xF0F2F2F7, 0, 0));
        sheet.setPadding(dp(8), dp(16), dp(8), dp(16));
        sheet.setClickable(true);

        TextView t = tv(title, 20, dk ? Color.WHITE : Color.BLACK, true);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setPadding(0, 0, 0, dp(12));
        sheet.addView(t, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        int cols = 4;
        int cellW = (sw - dp(16)) / cols;
        int cellH = dp(60) + dp(37);
        int rowsN = (list.size() + cols - 1) / cols;
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        for (int r = 0; r < rowsN; r++) {
            LinearLayout row = new LinearLayout(this);
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                if (idx >= list.size()) break;
                final App a = list.get(idx);
                AppCell cell = new AppCell(this, this);
                cell.bind(a, dp(60), g.textPx, true, dk ? Color.WHITE : Color.BLACK, prefs.anim());
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { open(a, v); }
                });
                cell.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) { menu(a, v, true); return true; }
                });
                row.addView(cell, new LinearLayout.LayoutParams(cellW, cellH));
            }
            grid.addView(row);
        }
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(grid);
        int contentH = rowsN * cellH;
        int maxH = Math.round(g.h * 0.6f);
        sheet.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.min(contentH, maxH)));

        overlay.addView(sheet, new FrameLayout.LayoutParams(sw,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        sheet.setScaleX(0.9f);
        sheet.setScaleY(0.9f);
        sheet.animate().scaleX(1f).scaleY(1f).setDuration(prefs.anim() ? 200 : 0).start();
    }

    // ------------------------------------------------------------ build UI

    private boolean dark() { return prefs.dark(this); }

    private int dp(float v) { return Math.round(v * g.k); }

    private TextView tv(String s, float pt, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, pt * g.k);
        t.setTypeface(font, bold ? Typeface.BOLD : Typeface.NORMAL);
        return t;
    }

    private void rebuild() {
        if (insTop < 0) return;
        closeOverlay(false);
        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        int w = Math.min(dm.widthPixels, dm.heightPixels);
        int h = Math.max(dm.widthPixels, dm.heightPixels);
        g = Geo.compute(prefs, w, h, insTop, insBottom);
        root.removeAllViews();

        List<String> hidden = prefs.list("hidden");
        List<String> dockKeys = dockList();
        List<App> home = new ArrayList<>();
        for (App a : apps) if (!hidden.contains(a.key) && !dockKeys.contains(a.key)) home.add(a);
        if (prefs.order() == 1) {
            Collections.sort(home, new java.util.Comparator<App>() {
                @Override public int compare(App x, App y) { return Long.compare(y.installed, x.installed); }
            });
        }

        int cap = g.cols * g.rows;
        int np = Math.max(1, (home.size() + cap - 1) / cap);
        pager = new Pager(this);
        for (int i = 0; i < np; i++) {
            int from = Math.min(home.size(), i * cap);
            int to = Math.min(home.size(), (i + 1) * cap);
            HomePage hp = new HomePage(this, this, g, new ArrayList<>(home.subList(from, to)), prefs.anim());
            hp.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View v, MotionEvent e) {
                    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                        touchX = e.getRawX();
                        touchY = e.getRawY();
                    }
                    return false;
                }
            });
            hp.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) { emptyMenu(); return true; }
            });
            pager.addView(hp);
        }
        libIndex = -1;
        if (prefs.library()) {
            libIndex = np;
            pager.addView(new LibraryPage(this, this, g, apps));
        }
        pageCount = pager.getChildCount();
        root.addView(pager, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        dots = new DotsView(this);
        FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(g.w, dp(14), Gravity.BOTTOM);
        dl.bottomMargin = Math.round(g.pillBottom + g.pillH / 2f - dp(7));
        root.addView(dots, dl);

        pill = new PillView(this);
        pill.setVisibility(prefs.pill() ? View.VISIBLE : View.GONE);
        pill.setBackground(Ui.glass(g.pillH / 2f, 0x3DFFFFFF, 0x2EFFFFFF, g.k));
        pill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSearch(false); }
        });
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(
                Math.round(g.pillW), Math.round(g.pillH), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        pl.bottomMargin = Math.round(g.pillBottom);
        root.addView(pill, pl);

        dock = new DockView(this);
        dock.setBackground(Ui.glass(g.dockCorner, 0x3DFFFFFF, 0x40FFFFFF, g.k));
        for (final String key : dockKeys) {
            final App a = byKey.get(key);
            if (a == null) continue;
            AppCell cell = new AppCell(this, this);
            cell.bind(a, g.iconPx, g.textPx, false, Color.WHITE, prefs.anim());
            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { open(a, v); }
            });
            cell.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) { menu(a, v, false); return true; }
            });
            dock.addView(cell);
        }
        FrameLayout.LayoutParams kl = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(g.dockH),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        kl.bottomMargin = Math.round(g.dockBottom);
        root.addView(dock, kl);

        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        curPage = Math.max(0, Math.min(curPage, pageCount - 1));
        pager.setPage(curPage, false);
        pager.swipeDownEnabled = curPage != libIndex;
        pager.onSwipeDown = new Runnable() {
            @Override public void run() { openSearch(false); }
        };
        pager.listener = new Pager.Listener() {
            @Override public void onScroll(float pos) { onPagerScroll(pos); }
        };
        onPagerScroll(curPage);
        appliedVer = prefs.version();
    }

    private void onPagerScroll(float pos) {
        if (dots == null || pager == null) return;
        dots.set(pageCount, pos);
        int p = Math.round(pos);
        if (p != curPage) {
            curPage = p;
            pager.swipeDownEnabled = curPage != libIndex;
        }
        float f = libIndex > 0 ? Math.max(0f, Math.min(1f, pos - (libIndex - 1))) : 0f;
        if (dock != null) {
            dock.setAlpha(1f - f);
            dock.setTranslationY(f * g.dockH * 0.6f);
            dock.setVisibility(f >= 0.99f ? View.INVISIBLE : View.VISIBLE);
        }
        if (pill != null) pill.setAlpha(1f - f);
        dots.setAlpha(prefs.pill() ? f : 1f);
    }

    private void emptyMenu() {
        List<MI> it = new ArrayList<>();
        it.add(new MI("Pengaturan Launcher", false, new Runnable() {
            @Override public void run() { startActivity(new Intent(MainActivity.this, SettingsActivity.class)); }
        }));
        it.add(new MI("Ganti Wallpaper", false, new Runnable() {
            @Override public void run() {
                try {
                    startActivity(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper"));
                } catch (Exception ignored) { }
            }
        }));
        it.add(new MI("Cari", false, new Runnable() {
            @Override public void run() { openSearch(false); }
        }));
        showMenu((int) touchX, (int) touchY, (int) touchY, null, it);
    }

    // ------------------------------------------------------------ overlay

    private boolean blurOk() {
        try {
            return Build.VERSION.SDK_INT >= 31 && getWindowManager().isCrossWindowBlurEnabled();
        } catch (Throwable t) {
            return false;
        }
    }

    private void blur(boolean on) {
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                getWindow().setBackgroundBlurRadius(on && blurOk() ? 60 : 0);
            } catch (Throwable ignored) { }
        }
    }

    private void startOverlay(int bg) {
        overlayOpen = true;
        kb = 0;
        overlay.animate().cancel();
        overlay.removeAllViews();
        overlay.setPadding(0, 0, 0, 0);
        overlay.setBackgroundColor(bg);
        overlay.setVisibility(View.VISIBLE);
        overlay.setAlpha(0f);
        overlay.animate().alpha(1f).setDuration(prefs.anim() ? 160 : 0).start();
        blur(true);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && root != null) imm.hideSoftInputFromWindow(root.getWindowToken(), 0);
    }

    private void closeOverlay(boolean animate) {
        if (!overlayOpen) return;
        overlayOpen = false;
        kb = 0;
        hideKeyboard();
        blur(false);
        searchField = null;
        overlay.animate().cancel();
        if (animate && prefs.anim()) {
            overlay.animate().alpha(0f).setDuration(140).withEndAction(new Runnable() {
                @Override public void run() {
                    if (!overlayOpen) {
                        overlay.setVisibility(View.GONE);
                        overlay.removeAllViews();
                        overlay.setPadding(0, 0, 0, 0);
                    }
                }
            }).start();
        } else {
            overlay.setVisibility(View.GONE);
            overlay.removeAllViews();
            overlay.setPadding(0, 0, 0, 0);
        }
    }

    private void showMenu(int cx, int top, int bottom, App lift, List<MI> items) {
        boolean dk = dark();
        startOverlay(0x59000000);

        View scrim = new View(this);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeOverlay(true); }
        });
        overlay.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(Ui.glass(dp(14), dk ? 0xF22C2C2E : 0xF2F7F7F7, 0, 0));
        for (int i = 0; i < items.size(); i++) {
            final MI m = items.get(i);
            TextView t = tv(m.t, 17, m.danger ? 0xFFFF453A : (dk ? Color.WHITE : Color.BLACK), false);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(dp(16), 0, dp(16), 0);
            t.setClickable(true);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    closeOverlay(true);
                    if (m.r != null) m.r.run();
                }
            });
            panel.addView(t, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));
            if (i < items.size() - 1) {
                View dv = new View(this);
                dv.setBackgroundColor(dk ? 0x33FFFFFF : 0x22000000);
                panel.addView(dv, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 1));
            }
        }

        int pw = dp(250);
        panel.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int ph = panel.getMeasuredHeight();
        int x = Math.max(dp(12), Math.min(g.w - pw - dp(12), cx - pw / 2));
        int gap = dp(12);
        boolean below = bottom + gap + ph < g.h - insBottom - dp(16);
        int y = below ? bottom + gap : top - gap - ph;
        y = Math.max(insTop + dp(8), y);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(pw, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = x;
        lp.topMargin = y;
        overlay.addView(panel, lp);
        panel.setPivotX(cx - x);
        panel.setPivotY(below ? 0 : ph);
        panel.setScaleX(0.85f);
        panel.setScaleY(0.85f);
        panel.animate().scaleX(1f).scaleY(1f).setDuration(prefs.anim() ? 180 : 0).start();

        if (lift != null) {
            IconView iv = new IconView(lift, g.iconPx);
            FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(g.iconPx, g.iconPx);
            ip.leftMargin = cx - g.iconPx / 2;
            ip.topMargin = top;
            overlay.addView(iv, ip);
            iv.setScaleX(1.08f);
            iv.setScaleY(1.08f);
        }
    }

    // ------------------------------------------------------------ Spotlight / hasil cari

    private void renderResults(String q) {
        if (results == null) return;
        boolean dk = dark();
        results.removeAllViews();
        lastResults = new ArrayList<>();
        String ql = q.trim().toLowerCase(Locale.getDefault());

        if (ql.isEmpty()) {
            if (libMode) renderAZ(dk);
            else renderSuggestions(dk);
            return;
        }
        List<App> pref = new ArrayList<>(), cont = new ArrayList<>();
        for (App a : apps) {
            if (a.lower.startsWith(ql) || a.lower.contains(" " + ql)) pref.add(a);
            else if (a.lower.contains(ql)) cont.add(a);
        }
        pref.addAll(cont);
        if (pref.size() > 60) pref = new ArrayList<>(pref.subList(0, 60));
        lastResults = pref;
        if (pref.isEmpty()) {
            TextView t = tv("Tidak ada hasil", 15, 0xFF8E8E93, false);
            t.setPadding(dp(4), dp(16), 0, 0);
            results.addView(t);
            return;
        }
        for (App a : pref) results.addView(resultRow(a, dk));
    }

    private void renderSuggestions(boolean dk) {
        List<App> rec = new ArrayList<>(apps);
        Collections.sort(rec, new java.util.Comparator<App>() {
            @Override public int compare(App x, App y) { return Long.compare(y.installed, x.installed); }
        });
        rec = new ArrayList<>(rec.subList(0, Math.min(8, rec.size())));
        lastResults = rec;
        results.addView(sectionTitle("Saran App", dk));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.glass(dp(20), dk ? 0x1FFFFFFF : 0x14000000, 0, 0));
        box.setPadding(dp(4), dp(10), dp(4), dp(4));
        int cellW = (g.w - dp(32) - dp(8)) / 4;
        int cellH = g.iconPx + dp(37);
        for (int i = 0; i < rec.size(); i += 4) {
            LinearLayout row = new LinearLayout(this);
            for (int j = 0; j < 4 && i + j < rec.size(); j++) {
                final App a = rec.get(i + j);
                AppCell cell = new AppCell(this, this);
                cell.bind(a, g.iconPx, g.textPx, true, dk ? Color.WHITE : Color.BLACK, prefs.anim());
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { open(a, v); }
                });
                cell.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) { menu(a, v, true); return true; }
                });
                row.addView(cell, new LinearLayout.LayoutParams(cellW, cellH));
            }
            box.addView(row);
        }
        results.addView(box);
    }

    private void renderAZ(boolean dk) {
        char last = 0;
        for (App a : apps) {
            char c = a.label.isEmpty() ? '#' : Character.toUpperCase(a.label.charAt(0));
            if (!Character.isLetter(c)) c = '#';
            if (c != last) {
                last = c;
                results.addView(sectionTitle(String.valueOf(c), dk));
            }
            results.addView(resultRow(a, dk));
        }
    }

    private TextView sectionTitle(String s, boolean dk) {
        TextView t = tv(s, 15, dk ? 0xCCFFFFFF : 0xCC000000, true);
        t.setPadding(dp(4), dp(14), 0, dp(6));
        return t;
    }

    private View resultRow(final App a, boolean dk) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(7), 0, dp(7));
        final IconView iv = new IconView(a, dp(40));
        r.addView(iv);
        TextView t = tv(a.label, 17, dk ? Color.WHITE : Color.BLACK, false);
        t.setPadding(dp(14), 0, 0, 0);
        t.setSingleLine(true);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { open(a, iv); }
        });
        r.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) { menu(a, iv, true); return true; }
        });
        return r;
    }

    // ------------------------------------------------------------ view kecil

    private final class IconView extends View {
        private final App a;
        private final int px;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        IconView(App a, int px) {
            super(MainActivity.this);
            this.a = a;
            this.px = px;
        }

        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(px, px); }

        @Override protected void onDraw(Canvas c) {
            Bitmap b = icon(a, px, this);
            if (b != null) c.drawBitmap(b, 0, 0, p);
        }
    }

    private final class DockView extends ViewGroup {
        DockView(Context c) { super(c); }

        @Override protected void onMeasure(int wms, int hms) {
            int n = getChildCount();
            float slotW = g.dockW / g.dockSlots;
            float wpx = n >= g.dockSlots ? g.dockW : Math.max(n, 1) * slotW + dp(20);
            setMeasuredDimension(Math.round(wpx), Math.round(g.dockH));
            int cw = MeasureSpec.makeMeasureSpec(Math.round(slotW), MeasureSpec.EXACTLY);
            int ch = MeasureSpec.makeMeasureSpec(g.iconPx, MeasureSpec.EXACTLY);
            for (int i = 0; i < n; i++) getChildAt(i).measure(cw, ch);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int n = getChildCount();
            float slotW = g.dockW / g.dockSlots;
            float start = ((r - l) - n * slotW) / 2f;
            int top = Math.round((g.dockH - g.iconPx) / 2f);
            for (int i = 0; i < n; i++) {
                int left = Math.round(start + i * slotW);
                getChildAt(i).layout(left, top, left + Math.round(slotW), top + g.iconPx);
            }
        }
    }

    private final class PillView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);

        PillView(Context c) {
            super(c);
            tp.setColor(0xE6FFFFFF);
            tp.setTextSize(15f * g.k);
            tp.setTypeface(font);
            setContentDescription("Cari");
        }

        @Override protected void onDraw(Canvas c) {
            float cy = getHeight() / 2f;
            float icon = 15f * g.k, gapPx = 6f * g.k;
            float tw = tp.measureText("Cari");
            float x0 = (getWidth() - (icon + gapPx + tw)) / 2f;
            Ui.magnifier(c, p, x0, cy, icon, 0xE6FFFFFF, 1.7f * g.k);
            c.drawText("Cari", x0 + icon + gapPx, cy - (tp.ascent() + tp.descent()) / 2f, tp);
        }
    }

    private final class DotsView extends View {
        private int n;
        private float pos;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        DotsView(Context c) { super(c); }

        void set(int n, float pos) {
            this.n = n;
            this.pos = pos;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            if (n < 2) return;
            float r = 3.2f * g.k, sp = 13f * g.k;
            float x0 = (getWidth() - (n - 1) * sp) / 2f, cy = getHeight() / 2f;
            for (int i = 0; i < n; i++) {
                float a = Math.max(0f, Math.min(1f, 1f - Math.abs(i - pos)));
                p.setColor(Color.argb((int) (0x55 + (0xFF - 0x55) * a), 255, 255, 255));
                c.drawCircle(x0 + i * sp, cy, r, p);
            }
        }
    }
}
