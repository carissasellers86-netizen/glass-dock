package com.glassdock.launcher;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 已安装应用查询 + 启动 + Dock 配置持久化。 */
public class AppRepository {

    private static final String PREFS = "glass_dock";
    private static final String KEY_DOCK = "dock_keys";
    private static final String KEY_HOME = "home_keys";

    private final Context context;
    private final PackageManager packageManager;

    public AppRepository(Context context) {
        this.context = context.getApplicationContext();
        this.packageManager = context.getPackageManager();
    }

    /**
     * 读取所有可启动应用，按中文拼音排序（Collator 比默认 String 排序自然得多）。
     * 必须在子线程调用：loadLabel / loadIcon 会读包信息。
     */
    public List<AppEntry> loadAllApps() {
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> infos;
        try {
            infos = packageManager.queryIntentActivities(intent, 0);
        } catch (Throwable t) {
            infos = new ArrayList<>();
        }

        Map<String, AppEntry> unique = new LinkedHashMap<>();
        for (ResolveInfo info : infos) {
            if (info == null || info.activityInfo == null) continue;
            String pkg = info.activityInfo.packageName;
            if (pkg == null || unique.containsKey(pkg)) continue;

            CharSequence label = null;
            try {
                label = info.loadLabel(packageManager);
            } catch (Throwable ignored) {
            }
            String name = label == null || label.length() == 0 ? pkg : label.toString();

            android.graphics.drawable.Drawable icon;
            try {
                icon = info.loadIcon(packageManager);
            } catch (Throwable t) {
                icon = null;
            }
            unique.put(pkg, new AppEntry(pkg, info.activityInfo.name, name, icon));
        }

        List<AppEntry> apps = new ArrayList<>(unique.values());
        final Collator collator = Collator.getInstance(Locale.CHINA);
        Collections.sort(apps, (a, b) -> collator.compare(a.label, b.label));
        return apps;
    }

    public void launch(AppEntry entry) {
        Intent intent = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(new ComponentName(entry.packageName, entry.activityName))
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.launch_failed, Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(context, R.string.launch_failed, Toast.LENGTH_SHORT).show();
        }
    }

    public AppEntry findByKey(String key, List<AppEntry> all) {
        if (key == null) return null;
        for (AppEntry entry : all) {
            if (entry.key().equals(key)) return entry;
        }
        return null;
    }

    // ------------------------------------------------------------- 布局配置

    public List<String> loadDockKeys() {
        return loadKeys(KEY_DOCK);
    }

    public void saveDockKeys(List<String> keys) {
        saveKeys(KEY_DOCK, keys);
    }

    public List<String> loadHomeKeys() {
        return loadKeys(KEY_HOME);
    }

    public void saveHomeKeys(List<String> keys) {
        saveKeys(KEY_HOME, keys);
    }

    private List<String> loadKeys(String prefKey) {
        String raw = prefs().getString(prefKey, "");
        List<String> keys = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return keys;
        for (String part : raw.split(";")) {
            if (!part.isEmpty()) keys.add(part);
        }
        return keys;
    }

    private void saveKeys(String prefKey, List<String> keys) {
        StringBuilder builder = new StringBuilder();
        for (String key : keys) {
            if (builder.length() > 0) builder.append(';');
            builder.append(key);
        }
        prefs().edit().putString(prefKey, builder.toString()).apply();
    }

    private SharedPreferences prefs() {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
