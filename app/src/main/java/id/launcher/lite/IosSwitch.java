package id.launcher.lite;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Toggle bergaya iOS (51x31pt, hijau 34C759). */
final class IosSwitch extends View {
    interface OnChange { void change(boolean on); }

    private final float d;
    private boolean on;
    private float t;   // 0..1
    private OnChange cb;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    IosSwitch(Context c, float density) {
        super(c);
        d = density;
        setClickable(true);
    }

    void setOnChange(OnChange c) { cb = c; }

    void setChecked(boolean v, boolean animate) {
        on = v;
        if (!animate) { t = v ? 1f : 0f; invalidate(); return; }
        ValueAnimator a = ValueAnimator.ofFloat(t, v ? 1f : 0f);
        a.setDuration(200);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator va) {
                t = (Float) va.getAnimatedValue();
                invalidate();
            }
        });
        a.start();
    }

    void toggle() {
        setChecked(!on, true);
        if (cb != null) cb.change(on);
    }

    @Override public boolean performClick() {
        toggle();
        return super.performClick();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(Math.round(51 * d), Math.round(31 * d));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        int offC = 0x52787880;
        int onC = 0xFF34C759;
        p.setColor(blend(offC, onC, t));
        r.set(0, 0, w, h);
        c.drawRoundRect(r, h / 2f, h / 2f, p);
        float kr = h / 2f - 2f * d;
        float cx = h / 2f + t * (w - h);
        p.setColor(0x33000000);
        c.drawCircle(cx, h / 2f + 1f * d, kr + 0.5f * d, p);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(cx, h / 2f, kr, p);
    }

    private static int blend(int a, int b, float t) {
        int aa = (int) (((a >>> 24) & 0xFF) * (1 - t) + ((b >>> 24) & 0xFF) * t);
        int rr = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int gg = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bb = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return (aa << 24) | (rr << 16) | (gg << 8) | bb;
    }
}
