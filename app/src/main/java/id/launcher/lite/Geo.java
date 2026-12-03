package id.launcher.lite;

/**
 * Semua ukuran dihitung dalam "pt" iPhone (lebar acuan 393pt = iPhone 15/16)
 * lalu diskalakan ke lebar layar Android, sehingga proporsinya sama di semua HP.
 */
final class Geo {
    float k;                       // px per pt
    int w, h, insTop, insBottom;
    int cols, rows, iconPx, dockSlots;
    float textPx, marginX, colPitch, rowPitch, topStart;
    float dockW, dockH, dockBottom, dockCorner;
    float pillW, pillH, pillBottom;
    boolean labels;

    static Geo compute(Prefs p, int w, int h, int insTop, int insBottom) {
        Geo g = new Geo();
        g.w = w; g.h = h; g.insTop = insTop; g.insBottom = insBottom;
        g.k = w / 393f;

        float[] scale = {0.9f, 1f, 1.18f};
        g.iconPx = Math.round(60f * g.k * scale[Math.max(0, Math.min(2, p.iconSize()))]);
        g.cols = Math.max(4, Math.min(6, p.cols()));
        float mx = g.cols == 4 ? 12f : (g.cols == 5 ? 8f : 4f);
        g.marginX = mx * g.k;
        g.colPitch = (w - 2f * g.marginX) / g.cols;

        g.labels = p.labels();
        g.textPx = 11.5f * g.k;
        g.rowPitch = g.iconPx + (g.labels ? 37f : 26f) * g.k;
        g.topStart = insTop + 20f * g.k;

        g.dockSlots = p.dockSlots();
        g.dockW = w - 24f * g.k;
        g.dockH = g.iconPx + 36f * g.k;
        g.dockCorner = g.dockH * 0.38f;
        g.dockBottom = insBottom * 0.5f + 8f * g.k;

        g.pillW = 92f * g.k;
        g.pillH = 34f * g.k;
        g.pillBottom = g.dockBottom + g.dockH + 14f * g.k;

        float avail = h - (g.pillBottom + g.pillH + 10f * g.k) - g.topStart;
        g.rows = Math.max(3, Math.min(7, (int) (avail / g.rowPitch)));
        return g;
    }
}
