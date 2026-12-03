package id.launcher.lite;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import java.util.List;

/** Kartu kategori ala App Library: panel kaca dengan 2x2 ikon (slot ke-4 = kluster mini). */
final class LibCard extends View {
    private final Host host;
    private final String title;
    private final List<App> apps;
    private final float k;
    private final int cw;
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF[] slots = new RectF[4];
    private final RectF tmp = new RectF();
    private final GestureDetector gd;

    LibCard(Context c, final Host h, final String title, final List<App> apps, float k, int cw) {
        super(c);
        this.host = h;
        this.title = title;
        this.apps = apps;
        this.k = k;
        this.cw = cw;
        bg.setColor(0x38FFFFFF);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(1f, k));
        stroke.setColor(0x33FFFFFF);
        tp.setColor(Color.WHITE);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(11.5f * k);
        tp.setTypeface(h.font());
        tp.setShadowLayer(3f * k, 0, k, 0x66000000);
        for (int i = 0; i < 4; i++) slots[i] = new RectF();
        setContentDescription(title);

        gd = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override public boolean onSingleTapUp(MotionEvent e) {
                int i = hit(e.getX(), e.getY());
                if (i >= 0 && i < apps.size() && !(i == 3 && apps.size() > 4)) {
                    host.open(apps.get(i), LibCard.this);
                } else {
                    host.openCategory(title, apps);
                }
                return true;
            }

            @Override public void onLongPress(MotionEvent e) {
                int i = hit(e.getX(), e.getY());
                if (i >= 0 && i < apps.size() && !(i == 3 && apps.size() > 4)) {
                    host.menu(apps.get(i), LibCard.this, true);
                }
            }
        });
    }

    private int hit(float x, float y) {
        layoutSlots();
        for (int i = 0; i < 4; i++) if (slots[i].contains(x, y)) return i;
        return -1;
    }

    private void layoutSlots() {
        float pad = 0.14f * cw, gap = 0.10f * cw, ic = (cw - 2 * pad - gap) / 2f;
        for (int i = 0; i < 4; i++) {
            int col = i % 2, row = i / 2;
            float x = pad + col * (ic + gap), y = pad + row * (ic + gap);
            slots[i].set(x, y, x + ic, y + ic);
        }
    }

    @Override
    protected void onMeasure(int wms, int hms) {
        setMeasuredDimension(cw, cw + Math.round(26 * k));
    }

    @Override
    protected void onDraw(Canvas c) {
        float r = 26f * k;
        tmp.set(0, 0, cw, cw);
        c.drawRoundRect(tmp, r, r, bg);
        c.drawRoundRect(tmp, r, r, stroke);
        layoutSlots();
        int n = apps.size();
        int ic = Math.round(slots[0].width());
        for (int i = 0; i < 4 && i < n; i++) {
            if (i == 3 && n > 4) {
                drawCluster(c, slots[3], ic);
            } else {
                Bitmap b = host.icon(apps.get(i), ic, this);
                if (b != null) c.drawBitmap(b, null, slots[i], ip);
            }
        }
        float y = cw + 6f * k - tp.ascent();
        String t = TextUtils.ellipsize(title, tp, cw - 8f * k, TextUtils.TruncateAt.END).toString();
        c.drawText(t, cw / 2f, y, tp);
    }

    private void drawCluster(Canvas c, RectF s, int ic) {
        float sub = s.width() * 0.46f, gap = s.width() - 2 * sub;
        for (int j = 0; j < 4; j++) {
            int idx = 3 + j;
            if (idx >= apps.size()) break;
            int col = j % 2, row = j / 2;
            float x = s.left + col * (sub + gap), y = s.top + row * (sub + gap);
            Bitmap b = host.icon(apps.get(idx), ic, this);
            if (b != null) {
                RectF d = new RectF(x, y, x + sub, y + sub);
                c.drawBitmap(b, null, d, ip);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        gd.onTouchEvent(e);
        return true;
    }
}
