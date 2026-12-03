package id.launcher.lite;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;

final class Ui {
    private Ui() {}

    static GradientDrawable glass(float radius, int fill, int stroke, float strokeW) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radius);
        if (strokeW > 0) d.setStroke(Math.max(1, Math.round(strokeW)), stroke);
        return d;
    }

    /** Gambar ikon kaca pembesar dengan ukuran 'size' mulai dari (x, cy-size/2). */
    static void magnifier(Canvas c, Paint p, float x, float cy, float size, int color, float stroke) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(stroke);
        p.setColor(color);
        float r = size * 0.34f;
        float ccx = x + size * 0.42f, ccy = cy - size * 0.06f;
        c.drawCircle(ccx, ccy, r, p);
        c.drawLine(ccx + r * 0.72f, ccy + r * 0.72f, x + size * 0.95f, cy + size * 0.47f, p);
        p.setStyle(Paint.Style.FILL);
    }
}
