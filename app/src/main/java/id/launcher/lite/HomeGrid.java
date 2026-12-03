package id.launcher.lite;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Grid tetap cols x rows; tinggi sel = tinggi area / rows. */
final class HomeGrid extends ViewGroup {
    final int cols, rows;

    HomeGrid(Context c, int cols, int rows) {
        super(c);
        this.cols = cols;
        this.rows = rows;
    }

    @Override
    protected void onMeasure(int wm, int hm) {
        int w = View.MeasureSpec.getSize(wm), h = View.MeasureSpec.getSize(hm);
        int cw = w / cols, ch = h / rows;
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(View.MeasureSpec.makeMeasureSpec(cw, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(ch, View.MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int cw = (r - l) / cols, ch = (b - t) / rows;
        for (int i = 0; i < getChildCount(); i++) {
            int x = (i % cols) * cw, y = (i / cols) * ch;
            getChildAt(i).layout(x, y, x + cw, y + ch);
        }
    }
}
