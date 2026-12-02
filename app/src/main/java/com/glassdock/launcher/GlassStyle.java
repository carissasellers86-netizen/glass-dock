package com.glassdock.launcher;

/**
 * 一套玻璃材质的配色。深浅两套对应 ColorOS 的深色 / 浅色模式。
 * 所有颜色都是 ARGB int。
 */
public final class GlassStyle {

    /** 面板顶部染色 */
    public final int tintTop;
    /** 面板底部染色（比顶部淡，制造厚度感） */
    public final int tintBottom;
    /** 轮廓光颜色（顶部最亮） */
    public final int rim;
    /** 颗粒噪点最大透明度（0-255） */
    public final int grain;

    private GlassStyle(int tintTop, int tintBottom, int rim, int grain) {
        this.tintTop = tintTop;
        this.tintBottom = tintBottom;
        this.rim = rim;
        this.grain = grain;
    }

    /** 深色模式：白色 20% → 7%，轮廓光 45% */
    public static GlassStyle dark() {
        return new GlassStyle(0x33FFFFFF, 0x12FFFFFF, 0x73FFFFFF, 16);
    }

    /** 浅色模式：白色 62% → 38%，轮廓光 95% */
    public static GlassStyle light() {
        return new GlassStyle(0x9EFFFFFF, 0x61FFFFFF, 0xF2FFFFFF, 10);
    }
}
