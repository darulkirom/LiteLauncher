package id.launcher.lite;

import android.content.ComponentName;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;

/** Satu entri launcher (activity) milik user utama. */
final class App {
    final String key;
    final String pkg;
    final String label;
    final ComponentName cn;
    final LauncherActivityInfo info;
    final boolean system;

    App(LauncherActivityInfo i) {
        info = i;
        cn = i.getComponentName();
        key = cn.flattenToString();
        pkg = cn.getPackageName();
        label = String.valueOf(i.getLabel());
        int f = i.getApplicationInfo().flags;
        system = (f & ApplicationInfo.FLAG_SYSTEM) != 0 && (f & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0;
    }
}
