# 玻璃 Dock · Glass Dock

把 ColorOS（Aquamorphic）那种「磨砂玻璃 + 顶部轮廓光」的质感，做成一个能装到 Android 手机上的**桌面 Dock**。

当前版本 v0.3.0 已经是一个可日常使用的极简桌面（Launcher）：壁纸 + 4×6 图标网格 + 底部玻璃 Dock + 上滑应用抽屉。

> 一加 / OPPO 的 ColorOS 会继续用 `com.android.launcher` 做默认桌面，本项目是**独立桌面**，装上后不会改动系统桌面，可随时切回。

## 玻璃材质

| 图层 | 做法 | 参数 |
|---|---|---|
| 1. 背景模糊 | 面板背后的壁纸裁切 → 1/6 降采样 → 三次盒式模糊 → 双线性放大 | 视觉半径 28dp |
| 2. 玻璃染色 | 顶部到底部的线性渐变 | 深色 `#33FFFFFF → #12FFFFFF`；浅色 `#9EFFFFFF → #61FFFFFF` |
| 3. 颗粒噪点 | 1dp 细噪点平铺 | 深色 α≤16，浅色 α≤10 |
| 4. 轮廓光 | 顶部最亮、向下 55% 淡出的描边 | 深色 `#73FFFFFF`；浅色 `#F2FFFFFF`，宽 1.1dp |

几何：高 72dp、圆角 22dp、左右边距 16dp、距底 24dp，图标 54dp。

## 桌面功能

- **图标网格**：4 列 × 6 行 = 24 个槽位，行高列宽用 GridLayout 权重均分，不同屏高自动适配
- **Dock**：4 个槽位，图标用系统真实图标，点击启动
- **应用抽屉**：桌面**上滑**（或空白处**长按**）打开，壁纸先模糊再压一层深色蒙版
- **编辑**：
  - 桌面图标长按 → 菜单「放到底部 Dock / 从桌面移除」
  - 抽屉里长按 → 菜单「添加到桌面 / 放到底部 Dock」
  - Dock 图标长按 → 确认后移出
- **壁纸跟随**：换壁纸后回到桌面会自动重新取图、重新模糊（靠 `WallpaperManager.getWallpaperId` 判断）
- **卸载清理**：应用被卸载后，桌面/Dock 里失效的槽位会自动清掉
- **返回键**：抽屉打开时收起抽屉；已是默认桌面时返回键不退出

## 怎么装到一加

### 1. 拿到 APK（不需要装 Android Studio）

详细步骤见 **[PUSH-TO-GITHUB.md](PUSH-TO-GITHUB.md)**，简述：

1. 在 GitHub 新建**空**仓库，把本目录**里面的所有内容**（含 `.github`）拖进网页上传区。
2. 打开仓库 **Actions → build-apk → Run workflow**。
3. 约 2 分钟后，运行页面底部 **Artifacts** 下载 `glass-dock-debug-apk`，解压得到 `app-debug.apk`。
4. 发到手机上安装（需在「设置 → 关于本机 → 版本信息」连点版本号开开发者选项）。

装了 Git 的话也可以用 `push.ps1` 一条命令推上去。

### 2. 启用

打开「玻璃 Dock」→ 先点 **预览桌面** 看效果（返回键退出）→ 满意后点 **设为默认桌面**，
或手动到「设置 → 应用 → 默认应用 → 桌面应用」里选「玻璃 Dock」。

### 3. 自定义 Dock

- 想换图标：抽屉里长按新应用 → 自动加到 Dock；Dock 满了（4 个）会提示。
- 想移出：在 Dock 上长按图标。

## 本地构建

Android Studio `Open` 本目录。命令行需要 JDK 17 + Android SDK 34：

```bash
gradle :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

## 代码结构

```
app/src/main/java/com/glassdock/launcher/
├── GlassTokens.java       材质几何参数（dp）
├── GlassStyle.java        深/浅两套配色
├── Blur.java              降采样 + 三次盒式模糊
├── Wallpaper.java         屏幕等大壁纸位图 + 壁纸版本号
├── GlassPanelLayout.java  ★ 玻璃面板本体
├── HomeRoot.java          整页手势（上滑开抽屉 / 长按开抽屉）
├── HomeGrid.java          4×6 桌面图标网格
├── DockView.java          Dock：玻璃面板 + 4 槽位图标
├── AppEntry.java          应用数据
├── AppRepository.java     应用查询 / 启动 / 桌面与 Dock 配置持久化
├── LauncherActivity.java  桌面
└── PreviewActivity.java   材质预览 + 设置入口
```

复用玻璃面板：

```java
GlassPanelLayout panel = findViewById(R.id.panel);
panel.setBackdrop(screenSizedWallpaper, wallpaperView); // 第二参数是位图对齐的视图
panel.setGlassStyle(GlassStyle.dark());
```

## 为什么不用 RenderEffect / RenderScript

- `RenderEffect`（API 31+）只能模糊视图**自身内容**，模糊不了"背后的东西"；真要做 blur-behind 得靠 `setBackgroundBlurRadius`，第三方应用基本拿不到跨窗口模糊。
- `RenderScript` 在 Android 12 已废弃。

所以走「裁背后壁纸 → 降采样 → 盒式模糊 → 放大」：全平台可用、零权限、一帧几十微秒。

## 已知限制

- 桌面只有一页 24 个槽位，多出来的应用请从抽屉启动（类似 iOS 的 App 资源库）
- 不支持桌面小组件（Widget）
- 不支持图标拖拽排序
- ColorOS 的"桌面设置"里可能仍显示旧桌面的选项，属于系统行为

## 下一步

- [ ] 图标长按拖拽排序
- [ ] 多页桌面 + 左右滑动
- [ ] 深浅色跟随系统
- [ ] 点击涟漪 / 图标轻微放大动效
