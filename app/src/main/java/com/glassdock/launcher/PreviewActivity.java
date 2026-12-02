package com.glassdock.launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.util.Collections;
import java.util.List;

/**
 * 材质预览页：真实壁纸 + 玻璃 Dock，用来在手机上直接判断质感。
 * 点右上角在深色 / 浅色玻璃之间切换。
 */
public class PreviewActivity extends Activity {

    private ImageView wallpaperView;
    private GlassPanelLayout dock;
    private Bitmap wallpaper;
    private boolean lightMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyEdgeToEdge();
        setContentView(R.layout.activity_preview);

        wallpaperView = findViewById(R.id.wallpaper);
        dock = findViewById(R.id.dock);
        Button toggle = findViewById(R.id.theme_toggle);
        Button setHome = findViewById(R.id.set_home);
        Button previewDesktop = findViewById(R.id.preview_desktop);

        DisplayMetrics metrics = getResources().getDisplayMetrics();
        wallpaper = Wallpaper.loadScreenBitmap(this, metrics.widthPixels, metrics.heightPixels);
        wallpaperView.setImageBitmap(wallpaper);

        dock.setBackdrop(wallpaper, wallpaperView);
        dock.setGlassStyle(GlassStyle.dark());

        fillDock();
        applyInsets();

        toggle.setOnClickListener(v -> {
            lightMode = !lightMode;
            dock.setGlassStyle(lightMode ? GlassStyle.light() : GlassStyle.dark());
            toggle.setText(lightMode ? R.string.to_dark : R.string.to_light);
        });

        setHome.setOnClickListener(v -> openHomeSettings());
        previewDesktop.setOnClickListener(v ->
                startActivity(new Intent(this, LauncherActivity.class)));
    }

    /** 跳到系统的「默认桌面」设置；部分 ROM 没有该页面就退回选择器 */
    private void openHomeSettings() {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS));
        } catch (Throwable notFound) {
            try {
                Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
                startActivity(Intent.createChooser(home, getString(R.string.choose_home)));
            } catch (Throwable ignored) {
                Toast.makeText(this, R.string.set_home_failed, Toast.LENGTH_LONG).show();
            }
        }
    }

    /** 用你手机上真实安装的 App 图标填充 Dock，避免假图标影响观感判断 */
    private void fillDock() {
        LinearLayout row = findViewById(R.id.dock_icons);
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = getPackageManager().queryIntentActivities(intent, 0);
        Collections.sort(apps, (a, b) ->
                a.activityInfo.packageName.compareTo(b.activityInfo.packageName));

        float density = getResources().getDisplayMetrics().density;
        int iconSize = Math.round(GlassTokens.ICON_SIZE * density);
        int count = Math.min(4, apps.size());
        for (int i = 0; i < count; i++) {
            ImageView icon = new ImageView(this);
            icon.setImageDrawable(apps.get(i).loadIcon(getPackageManager()));
            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(0, iconSize, 1f);
            icon.setLayoutParams(params);
            row.addView(icon);
        }
    }

    private void applyInsets() {
        View root = findViewById(R.id.root);
        final int baseMargin = Math.round(
                GlassTokens.DOCK_BOTTOM_MARGIN * getResources().getDisplayMetrics().density);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            ViewGroup.MarginLayoutParams params =
                    (ViewGroup.MarginLayoutParams) dock.getLayoutParams();
            int target = baseMargin + insets.getSystemWindowInsetBottom();
            if (params.bottomMargin != target) {
                params.bottomMargin = target;
                dock.setLayoutParams(params);
            }
            return insets;
        });
    }

    @SuppressWarnings("deprecation")
    private void applyEdgeToEdge() {
        Window window = getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false);
        }
        window.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }
}
