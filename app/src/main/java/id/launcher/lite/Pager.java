package id.launcher.lite;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.Scroller;

/** Pager horizontal ringan (tanpa AndroidX) dengan snap per halaman + swipe-down untuk Spotlight. */
final class Pager extends ViewGroup {
    interface Listener { void onScroll(float pos); }

    Listener listener;
    boolean swipeDownEnabled;
    Runnable onSwipeDown;

    private final Scroller scroller;
    private VelocityTracker vt;
    private float downX, downY, lastX;
    private boolean dragging, triggered;
    private final int slop, maxVel;
    private int page;

    Pager(Context c) {
        super(c);
        scroller = new Scroller(c, new DecelerateInterpolator(1.6f));
        ViewConfiguration vc = ViewConfiguration.get(c);
        slop = vc.getScaledTouchSlop();
        maxVel = vc.getScaledMaximumFlingVelocity();
    }

    int page() { return page; }

    void setPage(int p, boolean smooth) {
        int n = Math.max(1, getChildCount());
        p = Math.max(0, Math.min(n - 1, p));
        page = p;
        int w = getWidth();
        int x = p * w;
        if (!smooth || w == 0) {
            scroller.forceFinished(true);
            scrollTo(x, 0);
        } else {
            scroller.startScroll(getScrollX(), 0, x - getScrollX(), 0, 320);
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onMeasure(int wms, int hms) {
        int w = MeasureSpec.getSize(wms), h = MeasureSpec.getSize(hms);
        setMeasuredDimension(w, h);
        int cw = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY);
        int ch = MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY);
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(cw, ch);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l, h = b - t;
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).layout(i * w, 0, (i + 1) * w, h);
        if (!dragging && scroller.isFinished()) scrollTo(page * w, 0);
    }

    @Override
    protected void onScrollChanged(int l, int t, int ol, int ot) {
        super.onScrollChanged(l, t, ol, ot);
        if (listener != null && getWidth() > 0) listener.onScroll(l / (float) getWidth());
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), 0);
            postInvalidateOnAnimation();
        }
    }

    private int maxX() { return Math.max(0, (getChildCount() - 1) * getWidth()); }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (vt == null) vt = VelocityTracker.obtain();
        vt.addMovement(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = e.getX();
                downY = e.getY();
                triggered = false;
                dragging = !scroller.isFinished();
                if (dragging) scroller.forceFinished(true);
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = Math.abs(e.getX() - downX);
                float dy = e.getY() - downY;
                if (!dragging && !triggered) {
                    if (dx > slop && dx > Math.abs(dy)) {
                        dragging = true;
                        lastX = e.getX();
                    } else if (swipeDownEnabled && dy > slop * 2 && dy > dx * 1.5f) {
                        triggered = true;
                        if (onSwipeDown != null) onSwipeDown.run();
                    }
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!dragging) release();
                break;
        }
        return dragging || triggered;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (vt == null) vt = VelocityTracker.obtain();
        vt.addMovement(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = e.getX();
                downY = e.getY();
                triggered = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (triggered) return true;
                if (!dragging && Math.abs(e.getX() - downX) > slop
                        && Math.abs(e.getX() - downX) > Math.abs(e.getY() - downY)) {
                    dragging = true;
                    lastX = e.getX();
                }
                if (dragging) {
                    float dx = lastX - e.getX();
                    lastX = e.getX();
                    int nx = Math.max(0, Math.min(maxX(), getScrollX() + Math.round(dx)));
                    scrollTo(nx, 0);
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    vt.computeCurrentVelocity(1000, maxVel);
                    float vx = vt.getXVelocity();
                    int w = Math.max(1, getWidth());
                    float pos = getScrollX() / (float) w;
                    int base = (int) Math.floor(pos);
                    int target;
                    if (vx < -800) target = base + 1;
                    else if (vx > 800) target = (pos - base > 0.001f) ? base : base - 1;
                    else target = Math.round(pos);
                    dragging = false;
                    setPage(target, true);
                }
                triggered = false;
                release();
                return true;
        }
        return true;
    }

    private void release() {
        if (vt != null) { vt.recycle(); vt = null; }
    }
}
