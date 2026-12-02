package com.glassdock.launcher;

import android.graphics.drawable.Drawable;

/** 一个可启动的 App。 */
public class AppEntry {

    public final String packageName;
    public final String activityName;
    public final String label;
    public final Drawable icon;

    public AppEntry(String packageName, String activityName, String label, Drawable icon) {
        this.packageName = packageName;
        this.activityName = activityName;
        this.label = label;
        this.icon = icon;
    }

    /** 持久化用的唯一键 */
    public String key() {
        return packageName + "/" + activityName;
    }
}
