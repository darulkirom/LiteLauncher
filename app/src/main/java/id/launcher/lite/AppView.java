package id.launcher.lite;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** Ikon + label satu aplikasi. */
final class AppView extends View {
    App app;
    String key;
    private Bitmap bmp;
    private int iconPx;
    private boolean showLabel;
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private String shownText;
    private int shownW = -1;

    AppView(Context c) {
        super(c);
        tp.setTextSize(Ui.sp(c, 12));
        tp.setTextAlign(Paint.Align.CENTER);
        setClickable(true);
        setLongClickable(true);
    }

    void set(App a, int iconPx, boolean showLabel, int color, boolean shadow) {
        this.app = a;
        this.iconPx = iconPx;
        this.showLabel = showLabel;
        tp.setColor(color);
        if (shadow) tp.setShadowLayer(Ui.dp(getContext(), 2), 0, Ui.dp(getContext(), 1), 0x80000000);
        else tp.clearShadowLayer();
        shownW = -1;
        setContentDescription(a.label);
        invalidate();
    }

    void setBitmap(Bitmap b, String k) {
        bmp = b;
        key = k;
        invalidate();
    }

    @Override
    public void setPressed(boolean p) {
        super.setPressed(p);
        float s = p ? 0.92f : 1f;
        setScaleX(s);
        setScaleY(s);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (app == null) return;
        int w = getWidth(), h = getHeight();
        Paint.FontMetrics fm = tp.getFontMetrics();
        float lh = showLabel ? fm.descent - fm.ascent : 0;
        float gap = showLabel ? Ui.dp(getContext(), 6) : 0;
        float top = (h - (iconPx + gap + lh)) / 2f;
        if (bmp != null) {
            c.drawBitmap(bmp, (w - iconPx) / 2f, top, bp);
        }
        if (showLabel) {
            if (shownW != w) {
                shownText = TextUtils.ellipsize(app.label, tp, w - Ui.dp(getContext(), 8), TextUtils.TruncateAt.END).toString();
                shownW = w;
            }
            c.drawText(shownText, w / 2f, top + iconPx + gap - fm.ascent, tp);
        }
    }
}
