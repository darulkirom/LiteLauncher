package id.launcher.lite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

final class Ui {
    private Ui() {}

    static final int MAG = 0, MIC = 1;

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static float sp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().scaledDensity;
    }

    static GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    /** Glyph garis sederhana (kaca pembesar / mikrofon), digambar dengan Canvas. */
    static void glyph(Canvas c, Paint p, float cx, float cy, float s, int type) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(Math.max(2f, s * 0.09f));
        if (type == MAG) {
            float ox = cx - s * 0.07f, oy = cy - s * 0.07f, r = s * 0.3f;
            c.drawCircle(ox, oy, r, p);
            c.drawLine(ox + r * 0.707f, oy + r * 0.707f, cx + s * 0.34f, cy + s * 0.34f, p);
        } else {
            float w = s * 0.26f;
            c.drawRoundRect(new RectF(cx - w / 2, cy - s * 0.38f, cx + w / 2, cy + s * 0.06f), w / 2, w / 2, p);
            c.drawArc(new RectF(cx - s * 0.24f, cy - s * 0.2f, cx + s * 0.24f, cy + s * 0.26f), 0, 180, false, p);
            c.drawLine(cx, cy + s * 0.26f, cx, cy + s * 0.38f, p);
        }
    }

    static final class Glyph extends View {
        private final int type;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Glyph(Context c, int type, int color) {
            super(c);
            this.type = type;
            p.setColor(color);
        }

        @Override
        protected void onDraw(Canvas c) {
            glyph(c, p, getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()), type);
        }
    }
}
