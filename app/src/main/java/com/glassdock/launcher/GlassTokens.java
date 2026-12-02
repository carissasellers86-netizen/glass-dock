package com.glassdock.launcher;

/**
 * 玻璃材质的几何与光学参数，单位全部为 dp。
 * 设计画布按 360dp 宽输出，与 ColorOS 的 1080px / 3x 屏一一对应。
 */
public final class GlassTokens {

    /** Dock 玻璃面板高度 */
    public static final float DOCK_HEIGHT = 72f;
    /** 圆角半径 */
    public static final float DOCK_CORNER = 22f;
    /** 左右外边距 */
    public static final float DOCK_SIDE_MARGIN = 16f;
    /** 距屏幕底部 */
    public static final float DOCK_BOTTOM_MARGIN = 24f;

    /** 图标边长 */
    public static final float ICON_SIZE = 54f;

    /** 轮廓光宽度 */
    public static final float RIM_WIDTH = 1.1f;

    /** 背景模糊半径（视觉半径，非高斯 sigma） */
    public static final float BLUR_RADIUS = 28f;

    private GlassTokens() {
    }
}
