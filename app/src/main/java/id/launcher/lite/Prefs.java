package id.launcher.lite;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.List;

final class Prefs {
    private final SharedPreferences sp;

    Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("lite", Context.MODE_PRIVATE);
    }

    int getInt(String k, int d) { return sp.getInt(k, d); }
    boolean getBool(String k, boolean d) { return sp.getBoolean(k, d); }

    void putInt(String k, int v) {
        sp.edit().putInt(k, v).putLong("ver", System.nanoTime()).apply();
    }

    void putBool(String k, boolean v) {
        sp.edit().putBoolean(k, v).putLong("ver", System.nanoTime()).apply();
    }

    long version() { return sp.getLong("ver", 0); }

    int iconSize() { return getInt("iconSize", 1); }          // 0 kecil, 1 normal, 2 besar
    int cols() { return getInt("cols", 4); }                  // 4, 5, 6
    boolean labels() { return getBool("labels", true); }
    boolean iosIcons() { return getBool("ios", true); }
    int order() { return getInt("order", 0); }                // 0 abjad, 1 terbaru
    boolean newToLibrary() { return getBool("newLib", false); }
    int dockSlots() { return getInt("dockSlots", 4); }        // 4 / 5
    boolean pill() { return getBool("pill", true); }
    boolean library() { return getBool("library", true); }
    int theme() { return getInt("theme", 0); }                // 0 auto, 1 terang, 2 gelap
    boolean anim() { return getBool("anim", true); }

    List<String> list(String k) {
        String s = sp.getString(k, "");
        List<String> l = new ArrayList<>();
        if (s != null && !s.isEmpty()) {
            for (String x : s.split(";")) if (!x.isEmpty()) l.add(x);
        }
        return l;
    }

    void putList(String k, List<String> l) {
        sp.edit().putString(k, TextUtils.join(";", l)).putLong("ver", System.nanoTime()).apply();
    }

    boolean dark(Context c) {
        int t = theme();
        if (t == 1) return false;
        if (t == 2) return true;
        int m = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return m == Configuration.UI_MODE_NIGHT_YES;
    }

    void resetLayout() {
        sp.edit().remove("dock").remove("dockInit").remove("hidden")
                .putLong("ver", System.nanoTime()).apply();
    }
}
