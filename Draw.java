package dev.blend;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class Draw {
    public static final int BG = 0xD80B0B0D;
    public static final int WHITE = 0xFFF5F5F5;
    public static final int GRAY = 0xFF8C8C92;
    public static final int BLACK = 0xFF0C0C0E;

    public static int mix(int a, int b, float k) {
        int r = (int) (((a >> 16) & 255) * (1 - k) + ((b >> 16) & 255) * k);
        int g = (int) (((a >> 8) & 255) * (1 - k) + ((b >> 8) & 255) * k);
        int bl = (int) ((a & 255) * (1 - k) + (b & 255) * k);
        return (r << 16) | (g << 8) | bl;
    }

    private static int brightness(int color) {
        return (((color >> 16) & 255) * 3 + ((color >> 8) & 255) * 6 + (color & 255)) / 10;
    }

    /** Цвет текста, читаемый поверх заданного фона. */
    public static int on(int background) {
        return brightness(background) > 150 ? BLACK : WHITE;
    }

    /** Скруглённый прямоугольник: рисуется в реальных пикселях экрана со сглаженными краями. */
    public static void round(DrawContext c, int x, int y, int w, int h, int radius, int color) {
        float s = (float) MinecraftClient.getInstance().getWindow().getScaleFactor();
        var matrices = c.getMatrices();
        matrices.push();
        matrices.scale(1f / s, 1f / s, 1f);
        int px = Math.round(x * s), py = Math.round(y * s);
        int pw = Math.round(w * s), ph = Math.round(h * s);
        int r = Math.max(0, Math.min(Math.round(radius * s), Math.min(pw, ph) / 2));
        c.fill(px, py + r, px + pw, py + ph - r, color);
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            double inset = r - Math.sqrt(r * r - d * d);
            int full = (int) Math.ceil(inset);
            int top = py + i, bottom = py + ph - i - 1;
            c.fill(px + full, top, px + pw - full, top + 1, color);
            c.fill(px + full, bottom, px + pw - full, bottom + 1, color);
            int alpha = (int) ((color >>> 24) * (full - inset));
            if (full > 0 && alpha > 3) {
                int edge = (alpha << 24) | (color & 0xFFFFFF);
                int l = px + full - 1, rt = px + pw - full;
                c.fill(l, top, l + 1, top + 1, edge);
                c.fill(rt, top, rt + 1, top + 1, edge);
                c.fill(l, bottom, l + 1, bottom + 1, edge);
                c.fill(rt, bottom, rt + 1, bottom + 1, edge);
            }
        }
        matrices.pop();
    }

    /** Мягкая тень из нескольких полупрозрачных слоёв. */
    public static void shadow(DrawContext c, int x, int y, int w, int h, int radius, int layers) {
        for (int i = layers; i > 0; i--) {
            round(c, x - i, y - i + 2, w + i * 2, h + i * 2, radius + i, 0x0C000000);
        }
    }

    /** Тёмная «стеклянная» панель с тонкой рамкой и бликом сверху. */
    public static void panel(DrawContext c, int x, int y, int w, int h) {
        shadow(c, x, y, w, h, 6, 3);
        round(c, x, y, w, h, 6, 0x38FFFFFF);
        round(c, x + 1, y + 1, w - 2, h - 2, 5, 0xE80B0B0D);
        gradientLine(c, x + 8, y, w - 16, 1);
    }

    public static void gradientLine(DrawContext c, int x, int y, int w, int h) {
        for (int i = 0; i < w; i += 2) {
            c.fill(x + i, y, x + Math.min(i + 2, w), y + h, Config.get().theme.color(i / 200f));
        }
    }

    public static void text(DrawContext c, String s, int x, int y, int color) {
        c.drawText(MinecraftClient.getInstance().textRenderer, s, x, y, color, brightness(color) > 90);
    }

    public static int width(String s) {
        return MinecraftClient.getInstance().textRenderer.getWidth(s);
    }
}
