package id.launcher.lite;

import android.content.ComponentName;
import android.content.pm.ResolveInfo;
import java.util.Locale;

final class App {
    final String label, lower, pkg, key;
    final ComponentName cn;
    final ResolveInfo info;
    final int category;
    final long installed;
    final boolean system;

    App(String label, ResolveInfo ri, int category, long installed, boolean system) {
        this.label = label;
        this.lower = label.toLowerCase(Locale.getDefault());
        this.info = ri;
        this.pkg = ri.activityInfo.packageName;
        this.cn = new ComponentName(pkg, ri.activityInfo.name);
        this.key = cn.flattenToString();
        this.category = category;
        this.installed = installed;
        this.system = system;
    }
}
