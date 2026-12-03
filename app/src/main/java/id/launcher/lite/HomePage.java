package id.launcher.lite;

import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import java.util.List;

/** Satu halaman grid Home Screen (kolom x baris sesuai Geo). */
final class HomePage extends ViewGroup {
    private final Geo g;

    HomePage(Context c, final Host h, Geo g, List<App> apps, boolean anim) {
        super(c);
        this.g = g;
        setLongClickable(true);
        for (final App a : apps) {
            AppCell cell = new AppCell(c, h);
            cell.bind(a, g.iconPx, g.textPx, g.labels, Color.WHITE, anim);
            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { h.open(a, v); }
            });
            cell.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) { h.menu(a, v, false); return true; }
            });
            addView(cell);
        }
    }

    @Override
    protected void onMeasure(int wms, int hms) {
        setMeasuredDimension(MeasureSpec.getSize(wms), MeasureSpec.getSize(hms));
        int cw = MeasureSpec.makeMeasureSpec(Math.round(g.colPitch), MeasureSpec.EXACTLY);
        int ch = MeasureSpec.makeMeasureSpec(Math.round(g.rowPitch), MeasureSpec.EXACTLY);
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(cw, ch);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < getChildCount(); i++) {
            int row = i / g.cols, col = i % g.cols;
            int left = Math.round(g.marginX + col * g.colPitch);
            int top = Math.round(g.topStart + row * g.rowPitch);
            getChildAt(i).layout(left, top, left + Math.round(g.colPitch), top + Math.round(g.rowPitch));
        }
    }
}
