package id.launcher.lite;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** Pengaturan launcher. Setiap perubahan menaikkan "ver" supaya layar utama dibangun ulang. */
final class Prefs {
    static final int[][] GRIDS = {{4, 5}, {5, 5}, {5, 6}};

    private final SharedPreferences sp;

    Prefs(Context c) {
        sp = c.getSharedPreferences("lite2", Context.MODE_PRIVATE);
    }

    int version() { return sp.getInt("ver", 0); }

    private SharedPreferences.Editor ed() {
        return sp.edit().putInt("ver", version() + 1);
    }

    int grid() {
        int g = sp.getInt("grid", 1);
        return g < 0 || g >= GRIDS.length ? 1 : g;
    }

    int cols() { return GRIDS[grid()][0]; }

    int rows() { return GRIDS[grid()][1]; }

    void setGrid(int g) { ed().putInt("grid", g).apply(); }

    boolean bool(String k, boolean d) { return sp.getBoolean(k, d); }

    void setBool(String k, boolean v) { ed().putBoolean(k, v).apply(); }

    List<String> list(String k) {
        String s = sp.getString(k, null);
        if (s == null) return null;
        List<String> out = new ArrayList<>();
        for (String p : s.split("\n")) if (!p.isEmpty()) out.add(p);
        return out;
    }

    void setList(String k, List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String s : l) sb.append(s).append('\n');
        ed().putString(k, sb.toString()).apply();
    }

    /** Hitung pemakaian untuk baris "aplikasi yang disarankan" (tidak memicu rebuild). */
    void use(String key) {
        sp.edit().putInt("u:" + key, uses(key) + 1).apply();
    }

    int uses(String key) { return sp.getInt("u:" + key, 0); }
}
