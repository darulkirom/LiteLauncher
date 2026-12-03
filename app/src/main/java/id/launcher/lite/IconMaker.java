package id.launcher.lite;

import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

/**
 * Ikon ala Pixel: adaptive icon memakai mask bawaan sistem, ikon lama dibungkus lingkaran putih,
 * dan (Android 13+) ikon bertema dari layer monochrome yang diwarnai dari palet wallpaper.
 */
final class IconMaker {
    private IconMaker() {}

    static Bitmap make(Context ctx, LauncherActivityInfo info, int s, boolean themed) {
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Drawable d = fresh(info.getIcon(0));
        if (d == null) return b;

        if (Build.VERSION.SDK_INT >= 26 && d instanceof AdaptiveIconDrawable) {
            Drawable dr = d;
            if (themed && Build.VERSION.SDK_INT >= 33) {
                Drawable mono = ((AdaptiveIconDrawable) d).getMonochrome();
                if (mono != null) {
                    Drawable m = fresh(mono);
                    m.setTint(Pal.iconFg(ctx));
                    dr = new AdaptiveIconDrawable(new ColorDrawable(Pal.iconBg(ctx)), m);
                }
            }
            dr.setBounds(0, 0, s, s);
            dr.draw(c);
        } else {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(Pal.legacyIconBg(ctx));
            c.drawCircle(s / 2f, s / 2f, s / 2f, p);
            int in = Math.round(s * 0.18f);
            d.setBounds(in, in, s - in, s - in);
            d.draw(c);
        }
        return b;
    }

    private static Drawable fresh(Drawable d) {
        if (d == null) return null;
        Drawable.ConstantState cs = d.getConstantState();
        return cs != null ? cs.newDrawable().mutate() : d;
    }
}
