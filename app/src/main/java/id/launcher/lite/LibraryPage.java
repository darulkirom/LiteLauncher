package id.launcher.lite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.text.TextPaint;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Halaman terakhir: Perpustakaan App (kartu kategori + bilah cari). */
final class LibraryPage extends ScrollView {

    private static final String[] ORDER = {
            "Baru Ditambahkan", "Sosial", "Hiburan", "Produktivitas", "Utilitas",
            "Game", "Info & Bacaan", "Kreativitas", "Perjalanan", "Lainnya"};

    static String catName(App a) {
        switch (a.category) {
            case 4: return "Sosial";
            case 1:
            case 2: return "Hiburan";
            case 0: return "Game";
            case 3: return "Kreativitas";
            case 5: return "Info & Bacaan";
            case 6: return "Perjalanan";
            case 7: return "Produktivitas";
            default: return a.system ? "Utilitas" : "Lainnya";
        }
    }

    static Map<String, List<App>> group(List<App> all) {
        Map<String, List<App>> m = new LinkedHashMap<>();
        for (String s : ORDER) m.put(s, new ArrayList<App>());
        for (App a : all) m.get(catName(a)).add(a);
        List<App> recent = new ArrayList<>();
        for (App a : all) if (!a.system) recent.add(a);
        if (recent.isEmpty()) recent.addAll(all);
        Collections.sort(recent, (x, y) -> Long.compare(y.installed, x.installed));
        m.put("Baru Ditambahkan", new ArrayList<>(recent.subList(0, Math.min(8, recent.size()))));
        Map<String, List<App>> out = new LinkedHashMap<>();
        for (Map.Entry<String, List<App>> e : m.entrySet()) {
            if (!e.getValue().isEmpty()) out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    private static final class Bar extends View {
        private final Geo g;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);

        Bar(Context c, Host h, Geo g) {
            super(c);
            this.g = g;
            tp.setColor(0xCCFFFFFF);
            tp.setTextSize(16f * g.k);
            tp.setTypeface(h.font());
            setBackground(Ui.glass(12f * g.k, 0x40FFFFFF, 0x33FFFFFF, g.k));
            setContentDescription("Perpustakaan App");
        }

        @Override
        protected void onDraw(Canvas c) {
            float cy = getHeight() / 2f;
            float icon = 16f * g.k;
            Ui.magnifier(c, p, 12f * g.k, cy, icon, 0xCCFFFFFF, 1.8f * g.k);
            c.drawText("Perpustakaan App", 12f * g.k + icon + 8f * g.k,
                    cy - (tp.ascent() + tp.descent()) / 2f, tp);
        }
    }

    LibraryPage(Context c, final Host h, Geo g, List<App> apps) {
        super(c);
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);

        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        int side = Math.round(20 * g.k);
        col.setPadding(side, Math.round(g.insTop + 10 * g.k), side,
                Math.round(g.pillBottom + g.pillH + 30 * g.k));

        Bar bar = new Bar(c, h, g);
        bar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { h.openSearch(true); }
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.round(40 * g.k));
        bp.bottomMargin = Math.round(16 * g.k);
        col.addView(bar, bp);

        int gap = Math.round(18 * g.k);
        int cw = (g.w - 2 * side - gap) / 2;
        List<Map.Entry<String, List<App>>> entries = new ArrayList<>(group(apps).entrySet());
        for (int i = 0; i < entries.size(); i += 2) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.TOP);
            for (int j = 0; j < 2 && i + j < entries.size(); j++) {
                Map.Entry<String, List<App>> e = entries.get(i + j);
                LibCard card = new LibCard(c, h, e.getKey(), e.getValue(), g.k, cw);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cw,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                if (j == 1) lp.leftMargin = gap;
                row.addView(card, lp);
            }
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rp.bottomMargin = Math.round(8 * g.k);
            col.addView(row, rp);
        }
        addView(col, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }
}
