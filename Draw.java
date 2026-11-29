package dev.blend;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class Draw {
    public static final int BG = 0xC0101018;
    public static final int WHITE = 0xFFF4F4F8;
    public static final int GRAY = 0xFF9A9AAE;

    public static int mix(int a, int b, float k) {
        int r = (int) (((a >> 16) & 255) * (1 - k) + ((b >> 16) & 255) * k);
        int g = (int) (((a >> 8) & 255) * (1 - k) + ((b >> 8) & 255) * k);
        int bl = (int) ((a & 255) * (1 - k) + (b & 255) * k);
        return (r << 16) | (g << 8) | bl;
    }

    /** Прямоугольник со скруглёнными углами. */
    public static void round(DrawContext c, int x, int y, int w, int h, int radius, int color) {
        int r = Math.min(radius, Math.min(w, h) / 2);
        c.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * r - d * d));
            c.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            c.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
    }

    /** Панель с переливающейся полоской сверху. */
    public static void panel(DrawContext c, int x, int y, int w, int h) {
        round(c, x, y, w, h, 4, BG);
        gradientLine(c, x + 4, y, w - 8, 1);
    }

    public static void gradientLine(DrawContext c, int x, int y, int w, int h) {
        for (int i = 0; i < w; i += 2) {
            c.fill(x + i, y, x + Math.min(i + 2, w), y + h, Config.get().theme.color(i / 200f));
        }
    }

    public static void text(DrawContext c, String s, int x, int y, int color) {
        c.drawText(MinecraftClient.getInstance().textRenderer, s, x, y, color, true);
    }

    public static int width(String s) {
        return MinecraftClient.getInstance().textRenderer.getWidth(s);
    }
}
