package id.launcher.lite;

import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.view.View;
import java.util.List;

interface Host {
    /** Bitmap ikon dari cache, atau null (dimuat async lalu requester di-invalidate). */
    Bitmap icon(App a, int px, View requester);
    void open(App a, View src);
    void menu(App a, View src, boolean fromLibrary);
    void openCategory(String title, List<App> apps);
    void openSearch(boolean libraryMode);
    Typeface font();
}
