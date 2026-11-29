package dev.blend;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MenuScreen extends Screen {
    private static final int COL_W = 122, ROW_H = 18, GAP = 8;

    private record Button(Hud.Box box, Runnable left, Runnable right) {}

    private final List<Button> buttons = new ArrayList<>();
    private Module dragging;
    private int grabX, grabY;

    public MenuScreen() {
        super(Text.literal("Blend Visuals"));
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        buttons.clear();
        c.fill(0, 0, width, height, 0x60000000);
        for (Hud.Box b : Hud.BOXES.values()) {
            c.drawBorder(b.x() - 1, b.y() - 1, b.w() + 2, b.h() + 2, 0x80FFFFFF);
        }

        Module.Category[] categories = Module.Category.values();
        int total = categories.length * COL_W + (categories.length - 1) * GAP;
        int startX = (width - total) / 2;
        int startY = Math.max(8, height / 2 - 110);

        for (int col = 0; col < categories.length; col++) {
            int x = startX + col * (COL_W + GAP);
            int y = startY;
            Draw.panel(c, x, y, COL_W, ROW_H);
            Draw.text(c, categories[col].title, x + 6, y + 5, Config.get().theme.color(col * 0.15f));
            y += ROW_H + 2;
            for (Module m : Module.values()) {
                if (m.category != categories[col]) continue;
                button(c, x, y, m.title, m.on(), mouseX, mouseY, m::toggle, m::toggle);
                y += ROW_H;
            }
            if (categories[col] == Module.Category.VIEW) {
                Config cfg = Config.get();
                y += 4;
                button(c, x, y, "Прицел: длина " + cfg.crosshairSize, false, mouseX, mouseY,
                        () -> cfg.crosshairSize = Math.min(12, cfg.crosshairSize + 1),
                        () -> cfg.crosshairSize = Math.max(1, cfg.crosshairSize - 1));
                y += ROW_H;
                button(c, x, y, "Прицел: зазор " + cfg.crosshairGap, false, mouseX, mouseY,
                        () -> cfg.crosshairGap = Math.min(10, cfg.crosshairGap + 1),
                        () -> cfg.crosshairGap = Math.max(0, cfg.crosshairGap - 1));
                y += ROW_H;
                button(c, x, y, hand("Рука X", cfg.handX), false, mouseX, mouseY,
                        () -> cfg.handX = clamp(cfg.handX + 0.05f), () -> cfg.handX = clamp(cfg.handX - 0.05f));
                y += ROW_H;
                button(c, x, y, hand("Рука Y", cfg.handY), false, mouseX, mouseY,
                        () -> cfg.handY = clamp(cfg.handY + 0.05f), () -> cfg.handY = clamp(cfg.handY - 0.05f));
                y += ROW_H;
                button(c, x, y, hand("Рука Z", cfg.handZ), false, mouseX, mouseY,
                        () -> cfg.handZ = clamp(cfg.handZ + 0.05f), () -> cfg.handZ = clamp(cfg.handZ - 0.05f));
            }
        }

        int themeY = Math.min(height - 36, startY + 186);
        Theme[] themes = Theme.values();
        int themeW = (total - (themes.length - 1) * GAP) / themes.length;
        for (int i = 0; i < themes.length; i++) {
            Theme t = themes[i];
            button(c, startX + i * (themeW + GAP), themeY, themeW, t.title, Config.get().theme == t,
                    mouseX, mouseY, () -> Config.get().theme = t, () -> Config.get().theme = t);
        }
        String help = "ЛКМ / ПКМ: изменить  •  тяните элементы HUD  •  СКМ по элементу: сброс позиции";
        Draw.text(c, help, (width - Draw.width(help)) / 2, height - 12, Draw.GRAY);
    }

    private static String hand(String label, float value) {
        return String.format(Locale.ROOT, "%s: %.2f", label, value);
    }

    private static float clamp(float v) {
        return Math.max(-1f, Math.min(1f, v));
    }

    private void button(DrawContext c, int x, int y, String label, boolean active,
                        int mx, int my, Runnable left, Runnable right) {
        button(c, x, y, COL_W, label, active, mx, my, left, right);
    }

    private void button(DrawContext c, int x, int y, int w, String label, boolean active,
                        int mx, int my, Runnable left, Runnable right) {
        Hud.Box box = new Hud.Box(x, y, w, ROW_H - 2);
        Draw.round(c, x, y, w, ROW_H - 2, 3, box.contains(mx, my) ? 0xE0262636 : Draw.BG);
        if (active) c.fill(x, y + 3, x + 2, y + ROW_H - 5, Config.get().theme.color(y / 200f));
        Draw.text(c, label, x + 7, y + 4, active ? Draw.WHITE : Draw.GRAY);
        buttons.add(new Button(box, left, right));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (Button b : buttons) {
            if (b.box().contains(mx, my) && (button == 0 || button == 1)) {
                (button == 0 ? b.left() : b.right()).run();
                Config.save();
                return true;
            }
        }
        for (var entry : Hud.BOXES.entrySet()) {
            Hud.Box box = entry.getValue();
            if (!box.contains(mx, my)) continue;
            if (button == 2) {
                Config.get().positions.remove(entry.getKey().name());
                Config.save();
            } else if (button == 0) {
                dragging = entry.getKey();
                grabX = (int) mx - box.x();
                grabY = (int) my - box.y();
            }
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(mx, my, button, dx, dy);
        Config.get().positions.put(dragging.name(), new int[]{(int) mx - grabX, (int) my - grabY});
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = null;
        Config.save();
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
