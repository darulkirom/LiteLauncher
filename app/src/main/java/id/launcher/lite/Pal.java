package id.launcher.lite;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;

/** Warna Material You (dynamic color) di Android 12+, dengan cadangan statis di bawahnya. */
final class Pal {
    private Pal() {}

    static boolean night(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    private static int sys(Context c, int res, int fallback) {
        if (Build.VERSION.SDK_INT >= 31) {
            try { return c.getColor(res); } catch (Exception ignored) { }
        }
        return fallback;
    }

    static int withAlpha(int color, int a) { return (color & 0x00FFFFFF) | (a << 24); }

    static int drawerBg(Context c) {
        int base = night(c) ? sys(c, android.R.color.system_neutral1_900, 0xFF1B1B1F)
                : sys(c, android.R.color.system_neutral1_10, 0xFFFEFBFF);
        return withAlpha(base, 0xEE);
    }

    static int pageBg(Context c) {
        return night(c) ? sys(c, android.R.color.system_neutral1_900, 0xFF1B1B1F)
                : sys(c, android.R.color.system_neutral1_10, 0xFFFEFBFF);
    }

    static int container(Context c) {
        return night(c) ? sys(c, android.R.color.system_neutral1_800, 0xFF2F3033)
                : sys(c, android.R.color.system_neutral1_100, 0xFFE3E2E6);
    }

    static int text(Context c) {
        return night(c) ? sys(c, android.R.color.system_neutral1_100, 0xFFE3E2E6)
                : sys(c, android.R.color.system_neutral1_900, 0xFF1B1B1F);
    }

    static int textVar(Context c) {
        return night(c) ? sys(c, android.R.color.system_neutral2_200, 0xFFC5C6D0)
                : sys(c, android.R.color.system_neutral2_700, 0xFF45464F);
    }

    static int accent(Context c) {
        return night(c) ? sys(c, android.R.color.system_accent1_200, 0xFFAAC7FF)
                : sys(c, android.R.color.system_accent1_600, 0xFF415F91);
    }

    /** Latar & glyph ikon bertema (themed icons). */
    static int iconBg(Context c) {
        return night(c) ? sys(c, android.R.color.system_accent1_800, 0xFF284777)
                : sys(c, android.R.color.system_accent1_100, 0xFFD6E3FF);
    }

    static int iconFg(Context c) {
        return night(c) ? sys(c, android.R.color.system_accent1_100, 0xFFD6E3FF)
                : sys(c, android.R.color.system_accent1_700, 0xFF2B4678);
    }

    static int legacyIconBg(Context c) {
        return night(c) ? 0xFF3A3B3F : 0xFFFFFFFF;
    }
}
