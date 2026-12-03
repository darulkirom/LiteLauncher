package id.launcher.lite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Pengaturan launcher bergaya iOS Settings (grouped inset list). */
public class SettingsActivity extends Activity {
    private Prefs p;
    private boolean dark;
    private float d;
    private Typeface tf;
    private LinearLayout content;
    private int bg, card, text, sub, sep;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = new Prefs(this);
        dark = p.dark(this);
        d = getResources().getDisplayMetrics().density;
        try { tf = Typeface.createFromAsset(getAssets(), "fonts/Inter-Medium.ttf"); }
        catch (Exception e) { tf = Typeface.create("sans-serif-medium", Typeface.NORMAL); }

        bg = dark ? 0xFF000000 : 0xFFF2F2F7;
        card = dark ? 0xFF1C1C1E : 0xFFFFFFFF;
        text = dark ? 0xFFFFFFFF : 0xFF000000;
        sub = 0xFF8E8E93;
        sep = dark ? 0xFF38383A : 0xFFC6C6C8;

        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        if (!dark && Build.VERSION.SDK_INT >= 23) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(bg);
        sv.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        sv.addView(content);
        setContentView(sv);
        build();
    }

    private int dp(float v) { return Math.round(v * d); }

    private void build() {
        content.removeAllViews();
        content.setPadding(dp(16), dp(24), dp(16), dp(40));

        TextView title = new TextView(this);
        title.setText("Pengaturan");
        title.setTextColor(text);
        title.setTextSize(34);
        title.setTypeface(tf, Typeface.BOLD);
        content.addView(title);

        TextView subt = new TextView(this);
        subt.setText("Lite Launcher");
        subt.setTextColor(sub);
        subt.setTextSize(15);
        subt.setPadding(0, 0, 0, dp(8));
        content.addView(subt);

        section("LAYAR UTAMA");
        LinearLayout c = newCard();
        pick(c, "Ukuran Ikon", "iconSize", new String[]{"Kecil", "Normal", "Besar"}, null, 1);
        pick(c, "Jumlah Kolom", "cols", new String[]{"4", "5", "6"}, new int[]{4, 5, 6}, 4);
        sw(c, "Tampilkan Nama App", "labels", true);
        sw(c, "Bentuk Ikon iOS", "ios", true);
        sw(c, "Ikon Sistem Gaya iOS", "sysIcons", true);
        pick(c, "Urutan App", "order", new String[]{"Abjad", "Terbaru"}, null, 0);
        pickBool(c, "App Baru Diunduh", "newLib",
                new String[]{"Layar Utama & Library", "Hanya Library"});

        section("DOCK");
        c = newCard();
        pick(c, "Jumlah Slot Dock", "dockSlots", new String[]{"4", "5"}, new int[]{4, 5}, 4);

        section("PENCARIAN & LIBRARY");
        c = newCard();
        sw(c, "Tombol Cari di Layar Utama", "pill", true);
        sw(c, "Perpustakaan App", "library", true);

        section("TAMPILAN");
        c = newCard();
        pick(c, "Mode", "theme", new String[]{"Otomatis", "Terang", "Gelap"}, null, 0);
        sw(c, "Animasi", "anim", true);

        section("SISTEM");
        c = newCard();
        row(c, "Jadikan Launcher Default", isDefault() ? "Aktif" : "Belum", new View.OnClickListener() {
            @Override public void onClick(View v) { openDefaultSettings(); }
        });
        row(c, "Ganti Wallpaper", "", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper"));
                } catch (Exception e) {
                    Toast.makeText(SettingsActivity.this, "Tidak tersedia", Toast.LENGTH_SHORT).show();
                }
            }
        });
        row(c, "Atur Ulang Dock & Layout", "", new View.OnClickListener() {
            @Override public void onClick(View v) { confirmReset(); }
        });
        row(c, "Tentang & Lisensi", "", new View.OnClickListener() {
            @Override public void onClick(View v) { about(); }
        });
    }

    private boolean isDefault() {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo ri = getPackageManager().resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            return ri != null && getPackageName().equals(ri.activityInfo.packageName);
        } catch (Exception e) {
            return false;
        }
    }

    private void openDefaultSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (Exception e1) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
            } catch (Exception e2) {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            }
        }
    }

    private AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this, dark ? AlertDialog.THEME_DEVICE_DEFAULT_DARK
                : AlertDialog.THEME_DEVICE_DEFAULT_LIGHT);
    }

    private void confirmReset() {
        dialog().setTitle("Atur ulang layout?")
                .setMessage("Dock kembali ke bawaan dan semua app disembunyikan akan tampil lagi di Layar Utama.")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Atur Ulang", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface dlg, int w) {
                        p.resetLayout();
                        Toast.makeText(SettingsActivity.this, "Layout diatur ulang", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private void about() {
        dialog().setTitle("Lite Launcher")
                .setMessage("Launcher ringan bergaya iOS untuk arm64. Tidak berafiliasi dengan Apple.\n\n"
                        + "Font: Inter (SIL Open Font License 1.1).\n"
                        + "Glyph ikon sistem: Ionicons \u00A9 Ionic, lisensi MIT.\n"
                        + "Ikon & merek Apple tidak dipakai.")
                .setPositiveButton("OK", null).show();
    }

    // ---------- komponen UI ----------

    private void section(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(sub);
        t.setTextSize(13);
        t.setPadding(dp(16), dp(24), 0, dp(8));
        content.addView(t);
    }

    private LinearLayout newCard() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(Ui.glass(dp(10), card, 0, 0));
        content.addView(l, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return l;
    }

    private LinearLayout rowBase(LinearLayout cardView, String title) {
        if (cardView.getChildCount() > 0) {
            View dv = new View(this);
            dv.setBackgroundColor(sep);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1);
            lp.leftMargin = dp(16);
            cardView.addView(dv, lp);
        }
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), 0, dp(16), 0);
        r.setMinimumHeight(dp(48));
        r.setClickable(true);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(text);
        t.setTextSize(17);
        t.setTypeface(tf);
        r.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        cardView.addView(r, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return r;
    }

    private void row(LinearLayout cardView, String title, String value, View.OnClickListener click) {
        LinearLayout r = rowBase(cardView, title);
        if (!value.isEmpty()) {
            TextView v = new TextView(this);
            v.setText(value);
            v.setTextColor(sub);
            v.setTextSize(17);
            r.addView(v);
        }
        TextView chev = new TextView(this);
        chev.setText("  \u203A");
        chev.setTextColor(0xFFC7C7CC);
        chev.setTextSize(22);
        r.addView(chev);
        r.setOnClickListener(click);
    }

    private void sw(LinearLayout cardView, String title, final String key, boolean def) {
        LinearLayout r = rowBase(cardView, title);
        final IosSwitch s = new IosSwitch(this, d);
        s.setChecked(p.getBool(key, def), false);
        s.setOnChange(new IosSwitch.OnChange() {
            @Override public void change(boolean on) { p.putBool(key, on); }
        });
        r.addView(s);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { s.toggle(); }
        });
    }

    /** Pilihan integer. vals == null berarti nilai = indeks. */
    private void pick(LinearLayout cardView, final String title, final String key,
                      final String[] opts, final int[] vals, int def) {
        int cur = p.getInt(key, def);
        int idx = 0;
        for (int i = 0; i < opts.length; i++) {
            int v = vals == null ? i : vals[i];
            if (v == cur) idx = i;
        }
        final int sel = idx;
        row(cardView, title, opts[idx], new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog().setTitle(title).setSingleChoiceItems(opts, sel,
                        new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface dlg, int w) {
                                p.putInt(key, vals == null ? w : vals[w]);
                                dlg.dismiss();
                                build();
                            }
                        }).show();
            }
        });
    }

    private void pickBool(LinearLayout cardView, final String title, final String key,
                          final String[] opts) {
        final int sel = p.getBool(key, false) ? 1 : 0;
        row(cardView, title, opts[sel], new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog().setTitle(title).setSingleChoiceItems(opts, sel,
                        new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface dlg, int w) {
                                p.putBool(key, w == 1);
                                dlg.dismiss();
                                build();
                            }
                        }).show();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }
}
