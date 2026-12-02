package com.glassdock.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 玻璃桌面。
 *
 * 布局：壁纸 + 4×6 图标网格 + 底部玻璃 Dock，上滑打开应用抽屉。
 * 编辑：桌面图标长按 → 菜单（放进 Dock / 从桌面移除）；抽屉里长按 → 菜单（添加到桌面 / 放进 Dock）。
 */
public class LauncherActivity extends Activity {

    private static final int DRAWER_DURATION = 260;
    private static final String PREFS = "glass_dock";
    private static final String PREF_HINT = "gesture_hint";

    private HomeRoot homeRoot;
    private HomeGrid homeGrid;
    private ImageView wallpaperView;
    private DockView dock;
    private FrameLayout drawer;
    private ImageView drawerBackground;
    private GridView grid;

    private AppRepository repository;
    private AppsAdapter adapter;
    private final List<AppEntry> allApps = new ArrayList<>();

    private Bitmap wallpaper;
    private Bitmap blurredWallpaper;
    private int wallpaperId = Integer.MIN_VALUE;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyEdgeToEdge();
        setContentView(R.layout.activity_launcher);

        repository = new AppRepository(this);
        homeRoot = findViewById(R.id.root);
        homeGrid = findViewById(R.id.home_grid);
        wallpaperView = findViewById(R.id.wallpaper);
        dock = findViewById(R.id.dock);
        drawer = findViewById(R.id.drawer);
        drawerBackground = findViewById(R.id.drawer_background);
        grid = findViewById(R.id.grid);

        adapter = new AppsAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, view, position, id) -> {
            AppEntry entry = adapter.getItem(position);
            closeDrawer();
            repository.launch(entry);
        });
        grid.setOnItemLongClickListener((parent, view, position, id) -> {
            showAppMenu(adapter.getItem(position), false);
            return true;
        });

        homeGrid.setListener(new HomeGrid.Listener() {
            @Override
            public void onLaunch(AppEntry entry) {
                repository.launch(entry);
            }

            @Override
            public void onLongPress(AppEntry entry) {
                showAppMenu(entry, true);
            }
        });

        dock.setListener(new DockView.Listener() {
            @Override
            public void onLaunch(AppEntry entry) {
                repository.launch(entry);
            }

            @Override
            public void onLongPress(AppEntry entry) {
                confirmRemoveFromDock(entry);
            }
        });

        homeRoot.setCallback(new HomeRoot.Callback() {
            @Override
            public void onSwipeUp() {
                openDrawer();
            }

            @Override
            public void onLongPress() {
                openDrawer();
            }
        });

        applyInsets();
        loadWallpaper(true);
        loadAppsAsync();
        showHintOnce();
    }

    // ------------------------------------------------------------- 壁纸

    private void loadWallpaper(boolean force) {
        int currentId = Wallpaper.id(this);
        if (!force && currentId == wallpaperId && wallpaper != null
                && !wallpaper.isRecycled()) {
            return;
        }
        wallpaperId = currentId;

        android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
        Bitmap bitmap = Wallpaper.loadScreenBitmap(this, metrics.widthPixels, metrics.heightPixels);
        if (bitmap == null) return;

        Bitmap old = wallpaper;
        wallpaper = bitmap;
        wallpaperView.setImageBitmap(wallpaper);
        dock.setBackdrop(wallpaper, wallpaperView);

        if (blurredWallpaper != null) {
            drawerBackground.setImageDrawable(null);
            blurredWallpaper.recycle();
            blurredWallpaper = null;
        }
        if (old != null && old != wallpaper && !old.isRecycled()) {
            old.recycle();
        }
    }

    // ------------------------------------------------------------- 应用列表

    private void loadAppsAsync() {
        executor.execute(() -> {
            final List<AppEntry> loaded = repository.loadAllApps();
            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                allApps.clear();
                allApps.addAll(loaded);
                adapter.setItems(new ArrayList<>(loaded));
                refreshHome();
                refreshDock();
            });
        });
    }

    private List<AppEntry> resolve(List<String> keys) {
        List<AppEntry> entries = new ArrayList<>();
        for (String key : keys) {
            AppEntry entry = repository.findByKey(key, allApps);
            if (entry != null) entries.add(entry);
        }
        return entries;
    }

    private void refreshHome() {
        List<String> keys = repository.loadHomeKeys();
        if (keys.isEmpty()) {
            for (int i = 0; i < Math.min(HomeGrid.CAPACITY, allApps.size()); i++) {
                keys.add(allApps.get(i).key());
            }
            repository.saveHomeKeys(keys);
        }
        List<String> valid = prune(keys);
        if (valid.size() != keys.size()) {
            repository.saveHomeKeys(valid);
        }
        homeGrid.setApps(resolve(valid));
    }

    private void refreshDock() {
        List<String> keys = repository.loadDockKeys();
        if (keys.isEmpty()) {
            for (int i = 0; i < Math.min(DockView.CAPACITY, allApps.size()); i++) {
                keys.add(allApps.get(i).key());
            }
            repository.saveDockKeys(keys);
        }
        List<String> valid = prune(keys);
        if (valid.size() != keys.size()) {
            repository.saveDockKeys(valid);
        }
        dock.setApps(resolve(valid));
    }

    /** 卸载掉的应用会留下失效的 key，这里顺手清掉，免得白占槽位 */
    private List<String> prune(List<String> keys) {
        List<String> valid = new ArrayList<>();
        for (String key : keys) {
            if (repository.findByKey(key, allApps) != null) valid.add(key);
        }
        return valid;
    }

    private void addToHome(AppEntry entry) {
        List<String> keys = repository.loadHomeKeys();
        if (keys.contains(entry.key())) {
            toast(R.string.home_exists);
            return;
        }
        if (keys.size() >= HomeGrid.CAPACITY) {
            toast(R.string.home_full);
            return;
        }
        keys.add(entry.key());
        repository.saveHomeKeys(keys);
        refreshHome();
        toast(R.string.home_added);
    }

    private void removeFromHome(AppEntry entry) {
        List<String> keys = repository.loadHomeKeys();
        if (!keys.remove(entry.key())) return;
        repository.saveHomeKeys(keys);
        refreshHome();
        toast(R.string.home_removed);
    }

    private void addToDock(AppEntry entry) {
        List<String> keys = repository.loadDockKeys();
        if (keys.contains(entry.key())) {
            toast(R.string.dock_exists);
            return;
        }
        if (keys.size() >= DockView.CAPACITY) {
            toast(R.string.dock_full);
            return;
        }
        keys.add(entry.key());
        repository.saveDockKeys(keys);
        refreshDock();
        toast(R.string.dock_added);
    }

    private void removeFromDock(AppEntry entry) {
        List<String> keys = repository.loadDockKeys();
        if (!keys.remove(entry.key())) return;
        repository.saveDockKeys(keys);
        refreshDock();
        toast(R.string.dock_removed);
    }

    // ------------------------------------------------------------- 菜单

    private void showAppMenu(AppEntry entry, boolean fromHome) {
        CharSequence[] items = fromHome
                ? new CharSequence[]{getString(R.string.add_to_dock),
                getString(R.string.remove_from_home)}
                : new CharSequence[]{getString(R.string.add_to_home),
                getString(R.string.add_to_dock)};

        new AlertDialog.Builder(this)
                .setTitle(entry.label)
                .setItems(items, (dialog, which) -> {
                    if (fromHome) {
                        if (which == 0) addToDock(entry);
                        else removeFromHome(entry);
                    } else {
                        if (which == 0) addToHome(entry);
                        else addToDock(entry);
                    }
                })
                .show();
    }

    private void confirmRemoveFromDock(final AppEntry entry) {
        new AlertDialog.Builder(this)
                .setTitle(entry.label)
                .setMessage(R.string.remove_dock_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.remove_from_dock,
                        (dialog, which) -> removeFromDock(entry))
                .show();
    }

    // ------------------------------------------------------------- 抽屉

    private void openDrawer() {
        if (drawer.getVisibility() == View.VISIBLE) return;
        ensureDrawerBackground();
        int height = drawer.getHeight() > 0
                ? drawer.getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        drawer.animate().cancel();
        drawer.setTranslationY(height);
        drawer.setVisibility(View.VISIBLE);
        homeRoot.setGestureEnabled(false);
        drawer.animate().translationY(0f)
                .setDuration(DRAWER_DURATION)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void closeDrawer() {
        if (drawer.getVisibility() != View.VISIBLE) return;
        int height = drawer.getHeight() > 0
                ? drawer.getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        drawer.animate().cancel();
        drawer.animate().translationY(height)
                .setDuration(DRAWER_DURATION)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    drawer.setVisibility(View.GONE);
                    homeRoot.setGestureEnabled(true);
                })
                .start();
    }

    private void hideDrawerImmediately() {
        drawer.animate().cancel();
        drawer.setVisibility(View.GONE);
        drawer.setTranslationY(0f);
        homeRoot.setGestureEnabled(true);
    }

    /** 抽屉背景 = 整屏壁纸模糊 + 深色蒙版，只在第一次打开时算一次 */
    private void ensureDrawerBackground() {
        if (blurredWallpaper != null && !blurredWallpaper.isRecycled()) return;
        if (wallpaper == null || wallpaper.isRecycled()) return;
        blurredWallpaper = Blur.blur(wallpaper, dp(42));
        if (blurredWallpaper != null) {
            drawerBackground.setImageBitmap(blurredWallpaper);
        }
    }

    private void showHintOnce() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (prefs.getBoolean(PREF_HINT, false)) return;
        prefs.edit().putBoolean(PREF_HINT, true).apply();
        Toast.makeText(this, R.string.swipe_hint, Toast.LENGTH_LONG).show();
    }

    // ------------------------------------------------------------- 系统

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

    @SuppressWarnings("deprecation")
    private void applyInsets() {
        final int gridTopBase = dp(18);
        final int gridGap = dp(10);
        final int dockBaseMargin = dp(GlassTokens.DOCK_BOTTOM_MARGIN);
        final int contentBaseTop = dp(22);
        final int gridBaseBottom = dp(20);

        homeRoot.setOnApplyWindowInsetsListener((view, insets) -> {
            int insetTop = insets.getSystemWindowInsetTop();
            int insetBottom = insets.getSystemWindowInsetBottom();

            ViewGroup.MarginLayoutParams gridParams =
                    (ViewGroup.MarginLayoutParams) homeGrid.getLayoutParams();
            int gridTop = gridTopBase + insetTop;
            int gridBottom = dp(GlassTokens.DOCK_HEIGHT) + dockBaseMargin
                    + insetBottom + gridGap;
            if (gridParams.topMargin != gridTop || gridParams.bottomMargin != gridBottom) {
                gridParams.topMargin = gridTop;
                gridParams.bottomMargin = gridBottom;
                homeGrid.setLayoutParams(gridParams);
            }

            ViewGroup.MarginLayoutParams dockParams =
                    (ViewGroup.MarginLayoutParams) dock.getLayoutParams();
            int dockBottom = dockBaseMargin + insetBottom;
            if (dockParams.bottomMargin != dockBottom) {
                dockParams.bottomMargin = dockBottom;
                dock.setLayoutParams(dockParams);
            }

            View content = findViewById(R.id.drawer_content);
            int top = contentBaseTop + insetTop;
            if (content.getPaddingTop() != top) {
                content.setPadding(content.getPaddingLeft(), top,
                        content.getPaddingRight(), content.getPaddingBottom());
            }

            int gridBottomPadding = gridBaseBottom + insetBottom;
            if (grid.getPaddingBottom() != gridBottomPadding) {
                grid.setPadding(grid.getPaddingLeft(), grid.getPaddingTop(),
                        grid.getPaddingRight(), gridBottomPadding);
            }
            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadWallpaper(false);
    }

    @Override
    protected void onPause() {
        super.onPause();
        hideDrawerImmediately();
    }

    @Override
    public void onBackPressed() {
        if (drawer.getVisibility() == View.VISIBLE) {
            closeDrawer();
            return;
        }
        // 已经是默认桌面：返回键什么都不做；只是"预览桌面"的话就退出
        if (!isDefaultHome()) {
            super.onBackPressed();
        }
    }

    /** 当前是不是系统默认桌面 */
    private boolean isDefaultHome() {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo info = getPackageManager()
                    .resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
            return info != null && info.activityInfo != null
                    && getPackageName().equals(info.activityInfo.packageName);
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
        mainHandler.removeCallbacksAndMessages(null);
        if (blurredWallpaper != null && !blurredWallpaper.isRecycled()) {
            blurredWallpaper.recycle();
            blurredWallpaper = null;
        }
        if (wallpaper != null && !wallpaper.isRecycled()) {
            wallpaper.recycle();
            wallpaper = null;
        }
    }

    private void toast(int resId) {
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show();
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    // ------------------------------------------------------------- 适配器

    private class AppsAdapter extends BaseAdapter {

        private List<AppEntry> items = new ArrayList<>();

        void setItems(List<AppEntry> newItems) {
            items = newItems;
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public AppEntry getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            if (view == null) {
                view = getLayoutInflater().inflate(R.layout.item_app, parent, false);
            }
            AppEntry entry = items.get(position);
            ImageView icon = view.findViewById(R.id.app_icon);
            TextView label = view.findViewById(R.id.app_label);
            icon.setImageDrawable(entry.icon);
            label.setText(entry.label);
            return view;
        }
    }
}
