package com.whoisfadi.liquidglass;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Reads the launchable apps installed on the device. */
public final class AppRepository {

    private AppRepository() {
    }

    public static List<AppItem> load(Context context) {
        PackageManager pm = context.getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved = pm.queryIntentActivities(intent, 0);
        List<AppItem> apps = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String self = context.getPackageName();

        for (ResolveInfo info : resolved) {
            if (info.activityInfo == null) {
                continue;
            }
            String pkg = info.activityInfo.packageName;
            if (pkg == null || pkg.equals(self)) {
                continue;
            }
            if (!seen.add(pkg)) {
                continue;
            }
            Drawable icon;
            try {
                icon = info.loadIcon(pm);
            } catch (Exception e) {
                continue;
            }
            if (icon == null) {
                continue;
            }
            CharSequence rawLabel = info.loadLabel(pm);
            String label = rawLabel == null ? pkg : rawLabel.toString();
            apps.add(new AppItem(label, pkg, icon));
        }

        Collections.sort(apps, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return apps;
    }
}
