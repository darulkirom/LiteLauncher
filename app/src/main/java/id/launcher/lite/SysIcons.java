package id.launcher.lite;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Ikon app sistem bergaya iOS: glyph Ionicons (MIT, diunduh GitHub Action ke assets/icons)
 * di atas tile gradien. Hanya dipakai untuk app SISTEM, app pihak ketiga tetap ikon aslinya.
 */
final class SysIcons {
    private SysIcons() {}

    static final class Role {
        final String glyph;
        final int top, bottom, glyphColor;
        Role(String glyph, int top, int bottom, int glyphColor) {
            this.glyph = glyph;
            this.top = top;
            this.bottom = bottom;
            this.glyphColor = glyphColor;
        }
    }

    private static final Map<String, Bitmap> GLYPHS = new HashMap<>();

    private static final int WHITE = 0xFFFFFFFF;

    private static boolean has(String s, String... keys) {
        for (String k : keys) if (s.contains(k)) return true;
        return false;
    }

    private static boolean is(String s, String... keys) {
        for (String k : keys) if (s.equals(k)) return true;
        return false;
    }

    static Role match(String pkg, String label) {
        String p = pkg.toLowerCase(Locale.ROOT);
        String l = label.toLowerCase(Locale.ROOT).trim();

        if (has(p, "dialer", "incallui") || is(l, "phone", "telepon", "dialer"))
            return new Role("call", 0xFF67E57F, 0xFF22B843, WHITE);
        if (has(p, "messaging", ".mms", "sms") || is(l, "messages", "pesan", "messaging"))
            return new Role("chatbubble", 0xFF67E57F, 0xFF22B843, WHITE);
        if (has(p, "com.android.browser", "sbrowser") || is(l, "browser", "internet", "peramban"))
            return new Role("compass", 0xFF4DB8FF, 0xFF0A6EF0, WHITE);
        if (has(p, "camera") || is(l, "camera", "kamera"))
            return new Role("camera", 0xFFA6A6AC, 0xFF6A6A70, WHITE);
        if (is(p, "com.android.settings") || p.endsWith(".settings") || is(l, "settings", "pengaturan"))
            return new Role("settings", 0xFFB0B0B6, 0xFF6E6E73, WHITE);
        if (has(p, "deskclock") || has(p, ".clock") || is(l, "clock", "jam"))
            return new Role("time", 0xFF3A3A3D, 0xFF000000, WHITE);
        if (has(p, "calendar") || is(l, "calendar", "kalender"))
            return new Role("calendar", 0xFFFFFFFF, 0xFFEDEDF2, 0xFFFF3B30);
        if (has(p, "gallery", "photoviewer") || is(l, "gallery", "galeri"))
            return new Role("images", 0xFFFFB84D, 0xFFFF3B6A, WHITE);
        if (has(p, "contacts") || is(l, "contacts", "kontak"))
            return new Role("people", 0xFFB8B8BE, 0xFF7C7C82, WHITE);
        if (has(p, "android.email") || is(l, "email", "mail"))
            return new Role("mail", 0xFF55B9FF, 0xFF1E6FF2, WHITE);
        if (has(p, "documentsui", "filemanager", "myfiles", "files") || is(l, "files", "file", "file saya", "my files"))
            return new Role("folder", 0xFF45A8FF, 0xFF0A62DB, WHITE);
        if (has(p, "calculator") || is(l, "calculator", "kalkulator"))
            return new Role("calculator", 0xFFFFAE40, 0xFFFF8200, WHITE);
        if (has(p, ".music") || is(l, "music", "musik"))
            return new Role("musical-notes", 0xFFFF7088, 0xFFFA2D48, WHITE);
        if (has(p, "notes", "notepad") || is(l, "notes", "catatan"))
            return new Role("document-text", 0xFFFFE566, 0xFFFFC400, WHITE);
        if (has(p, "recorder") || is(l, "recorder", "voice recorder", "perekam suara"))
            return new Role("mic", 0xFF3A3A3D, 0xFF000000, 0xFFFF3B30);
        if (has(p, "weather") || is(l, "weather", "cuaca"))
            return new Role("partly-sunny", 0xFF55B9FF, 0xFF2B7FE3, WHITE);
        return null;
    }

    static Bitmap glyph(AssetManager am, String name) {
        synchronized (GLYPHS) {
            if (GLYPHS.containsKey(name)) return GLYPHS.get(name);
            Bitmap b = null;
            try {
                InputStream in = am.open("icons/" + name + ".png");
                try { b = BitmapFactory.decodeStream(in); } finally { in.close(); }
            } catch (Exception ignored) { }
            GLYPHS.put(name, b);
            return b;
        }
    }
}
