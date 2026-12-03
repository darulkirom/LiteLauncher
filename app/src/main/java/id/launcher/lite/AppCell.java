package id.launcher.lite;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

/** Satu ikon + nama, digambar langsung (lebih ringan daripada TextView + ImageView). */
final class AppCell extends View {
    private final Host host;
    private App app;
    private int iconPx;
    private float textPx;
    private boolean labels, anim;
    private String shown;
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    AppCell(Context c, Host h) {
        super(c);
        host = h;
        setClickable(true);
        setLongClickable(true);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(h.font());
    }

    void bind(App a, int iconPx, float textPx, boolean labels, int color, boolean anim) {
        this.app = a;
        this.iconPx = iconPx;
        this.textPx = textPx;
        this.labels = labels;
        this.anim = anim;
        this.shown = null;
        tp.setTextSize(textPx);
        tp.setColor(color);
        if (color == Color.WHITE) tp.setShadowLayer(textPx * 0.25f, 0f, textPx * 0.08f, 0x66000000);
        else tp.clearShadowLayer();
        setContentDescription(a.label);
        setPivotY(iconPx / 2f);
        invalidate();
    }

    int iconSize() { return iconPx; }
    App app() { return app; }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        setPivotX(w / 2f);
        shown = null;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (app == null) return;
        float cx = getWidth() / 2f;
        Bitmap b = host.icon(app, iconPx, this);
        if (b != null) c.drawBitmap(b, cx - iconPx / 2f, 0f, ip);
        if (labels) {
            if (shown == null) {
                shown = TextUtils.ellipsize(app.label, tp, getWidth() - textPx * 0.6f,
                        TextUtils.TruncateAt.END).toString();
            }
            float y = iconPx + textPx * 0.5f - tp.ascent();
            c.drawText(shown, cx, y, tp);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (anim) animate().scaleX(0.9f).scaleY(0.9f).setDuration(110).start();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                animate().scaleX(1f).scaleY(1f).setDuration(160).start();
                break;
        }
        return super.onTouchEvent(e);
    }
}
