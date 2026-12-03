package id.launcher.lite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Bilah pencarian pil di bawah layar utama (gaya Pixel). */
final class SearchBarView extends View {
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ic = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String hint;
    private float lastX;

    SearchBarView(Context c, String hint) {
        super(c);
        this.hint = hint;
        tx.setTextSize(Ui.sp(c, 16));
        setClickable(true);
    }

    boolean micHit() { return lastX > getWidth() - Ui.dp(getContext(), 64); }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP) lastX = e.getX();
        return super.onTouchEvent(e);
    }

    @Override
    protected void onDraw(Canvas c) {
        Context x = getContext();
        float w = getWidth(), h = getHeight();
        bg.setColor(Pal.container(x));
        c.drawRoundRect(new RectF(0, 0, w, h), h / 2, h / 2, bg);
        ic.setColor(Pal.text(x));
        float s = Ui.dp(x, 24);
        Ui.glyph(c, ic, Ui.dp(x, 28), h / 2, s, Ui.MAG);
        Ui.glyph(c, ic, w - Ui.dp(x, 32), h / 2, s, Ui.MIC);
        tx.setColor(Pal.textVar(x));
        Paint.FontMetrics fm = tx.getFontMetrics();
        c.drawText(hint, Ui.dp(x, 56), h / 2 - (fm.ascent + fm.descent) / 2, tx);
    }
}
