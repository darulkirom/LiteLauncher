package id.launcher.lite;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

/** Membuat ikon berbentuk squircle ala iOS dari ikon Android (adaptive / legacy / tile sistem). */
final class IconMaker {
    private IconMaker() {}

    private static Path squircle(int s) {
        Path p = new Path();
        float r = s / 2f;
        double n = 5.0;   // eksponen superellipse, mendekati bentuk ikon iOS
        int steps = 120;
        for (int i = 0; i <= steps; i++) {
            double t = 2 * Math.PI * i / steps;
            double ct = Math.cos(t), st = Math.sin(t);
            float x = (float) (Math.signum(ct) * Math.pow(Math.abs(ct), 2.0 / n));
            float y = (float) (Math.signum(st) * Math.pow(Math.abs(st), 2.0 / n));
            if (i == 0) p.moveTo(r + r * x, r + r * y);
            else p.lineTo(r + r * x, r + r * y);
        }
        p.close();
        return p;
    }

    static Bitmap make(PackageManager pm, AssetManager am, ResolveInfo ri, int s,
                       boolean ios, boolean sysIcons) {
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);

        if (!ios) {
            Drawable d = fresh(ri.loadIcon(pm));
            d.setBounds(0, 0, s, s);
            d.draw(c);
            return b;
        }

        int layer = c.saveLayer(0, 0, s, s, null);
        boolean done = false;

        // 1) app sistem -> tile gradien + glyph Ionicons (kalau glyph tersedia)
        ApplicationInfo ai = ri.activityInfo.applicationInfo;
        boolean system = ai != null && (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        if (sysIcons && system) {
            SysIcons.Role role = SysIcons.match(ri.activityInfo.packageName,
                    String.valueOf(ri.loadLabel(pm)));
            if (role != null) {
                Bitmap gl = SysIcons.glyph(am, role.glyph);
                if (gl != null) {
                    Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
                    gp.setShader(new LinearGradient(0, 0, 0, s, role.top, role.bottom,
                            Shader.TileMode.CLAMP));
                    c.drawRect(0, 0, s, s, gp);
                    Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                    tint.setColorFilter(new PorterDuffColorFilter(role.glyphColor, PorterDuff.Mode.SRC_IN));
                    float gs = s * 0.56f, o = (s - gs) / 2f;
                    c.drawBitmap(gl, null, new RectF(o, o, o + gs, o + gs), tint);
                    done = true;
                }
            }
        }

        // 2) ikon asli app -> isi penuh squircle
        if (!done) {
            Drawable d = fresh(ri.loadIcon(pm));
            if (Build.VERSION.SDK_INT >= 26 && d instanceof AdaptiveIconDrawable) {
                AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
                // layer adaptive 108dp, area terlihat 72dp -> isi penuh squircle
                int pad = Math.round(s * 18f / 72f);
                Drawable bg = a.getBackground();
                Drawable fg = a.getForeground();
                if (bg != null) { bg.setBounds(-pad, -pad, s + pad, s + pad); bg.draw(c); }
                if (fg != null) { fg.setBounds(-pad, -pad, s + pad, s + pad); fg.draw(c); }
            } else {
                c.drawColor(0xFFF2F2F7);
                int in = Math.round(s * 0.1f);
                d.setBounds(in, in, s - in, s - in);
                d.draw(c);
            }
        }

        Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG);
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        c.drawPath(squircle(s), mask);
        c.restoreToCount(layer);
        return b;
    }

    private static Drawable fresh(Drawable d) {
        Drawable.ConstantState cs = d.getConstantState();
        return cs != null ? cs.newDrawable().mutate() : d;
    }
}
