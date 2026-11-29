package dev.blend;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

public final class MenuScreen extends Screen {
    private static final int SIDE = 104;

    private record Button(Hud.Box box, Runnable action) {}

    private record Slider(Hud.Box box, float min, float max, Consumer<Float> setter) {
        void set(double mouseX) {
            float k = (float) Math.max(0, Math.min(1, (mouseX - box.x()) / box.w()));
            setter.accept(min + (max - min) * k);
        }
    }

    private static Module.Category selected = Module.Category.HUD;

    private final List<Button> buttons = new ArrayList<>();
    private final List<Slider> sliders = new ArrayList<>();
    private final Map<String, Float> animations = new HashMap<>();
    private final long opened = System.currentTimeMillis();
    private long lastFrame = opened;
    private float step;
    private Slider sliding;
    private Module dragging;
    private int grabX, grabY;
    private Hud.Box window = new Hud.Box(0, 0, 0, 0);

    public MenuScreen() {
        super(Text.literal("Blend Visuals"));
    }

    /** Плавно подводит значение с именем key к цели. */
    private float animate(String key, float goal) {
        float value = animations.getOrDefault(key, goal);
        value += (goal - value) * step;
        animations.put(key, value);
        return value;
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        step = Math.min(1f, (now - lastFrame) / 70f);
        lastFrame = now;
        buttons.clear();
        sliders.clear();

        // Размытие и затемнение мира, поверх — чёткий HUD для перетаскивания.
        renderBackground(c, mouseX, mouseY, delta);
        Hud.render(c);
        for (Hud.Box b : Hud.BOXES.values()) {
            c.drawBorder(b.x() - 1, b.y() - 1, b.w() + 2, b.h() + 2, 0x50FFFFFF);
        }

        int w = Math.min(360, width - 8);
        int h = Math.min(232, height - 8);
        int x = (width - w) / 2;
        int y = (height - h) / 2;
        window = new Hud.Box(x, y, w, h);

        float t = Math.min(1f, (now - opened) / 220f);
        float ease = 1f - (1f - t) * (1f - t) * (1f - t);
        float scale = 0.9f + 0.1f * ease;
        var matrices = c.getMatrices();
        matrices.push();
        // Выше предметов HUD, чтобы они не просвечивали сквозь окно.
        matrices.translate(width / 2f, height / 2f + (1f - ease) * 14f, 400f);
        matrices.scale(scale, scale, 1f);
        matrices.translate(-width / 2f, -height / 2f, 0f);

        Draw.shadow(c, x, y, w, h, 10, 12);
        Draw.round(c, x, y, w, h, 10, 0x40FFFFFF);
        Draw.round(c, x + 1, y + 1, w - 2, h - 2, 9, 0xF2090909);
        Draw.round(c, x + 5, y + 5, SIDE - 6, h - 10, 7, 0xFF121214);

        sidebar(c, x, y, h, mouseX, mouseY);
        content(c, x + SIDE + 8, y, w - SIDE - 16, mouseX, mouseY);
        matrices.pop();
    }

    private void sidebar(DrawContext c, int x, int y, int h, int mx, int my) {
        var matrices = c.getMatrices();
        matrices.push();
        matrices.translate(x + 15f, y + 15f, 0f);
        matrices.scale(1.6f, 1.6f, 1f);
        Draw.text(c, "BLEND", 0, 0, Draw.WHITE);
        matrices.pop();
        Draw.text(c, "visuals", x + 15, y + 31, Draw.GRAY);

        int rowY = y + 50;
        for (Module.Category category : Module.Category.values()) {
            Hud.Box box = new Hud.Box(x + 11, rowY, SIDE - 18, 20);
            float active = animate("c" + category.name(), category == selected ? 1f : 0f);
            float hover = animate("h" + category.name(), box.contains(mx, my) ? 1f : 0f);
            int alpha = (int) (hover * 24);
            if (active < 0.99f) Draw.round(c, box.x(), box.y(), box.w(), box.h(), 6, (alpha << 24) | 0xFFFFFF);
            if (active > 0.01f) {
                Draw.round(c, box.x(), box.y(), box.w(), box.h(), 6, ((int) (active * 255) << 24) | 0xF5F5F5);
            }
            Draw.text(c, category.title, box.x() + 8, box.y() + 6, active > 0.5f ? Draw.BLACK : Draw.GRAY);
            buttons.add(new Button(box, () -> selected = category));
            rowY += 24;
        }

        Theme[] themes = Theme.values();
        int swatchY = y + h - 24;
        Draw.text(c, "Тема: " + Config.get().theme.title, x + 13, swatchY - 13, Draw.GRAY);
        for (int i = 0; i < themes.length; i++) {
            Theme theme = themes[i];
            int sx = x + 13 + i * 17;
            if (Config.get().theme == theme) Draw.round(c, sx - 2, swatchY - 2, 16, 16, 8, Draw.WHITE);
            Draw.round(c, sx - 1, swatchY - 1, 14, 14, 7, Draw.BLACK);
            Draw.round(c, sx, swatchY, 12, 12, 6, theme.color(0));
            buttons.add(new Button(new Hud.Box(sx - 2, swatchY - 2, 16, 16), () -> Config.get().theme = theme));
        }
    }

    private void content(DrawContext c, int x, int y, int w, int mx, int my) {
        Draw.text(c, selected.title, x + 2, y + 12, Draw.WHITE);
        c.fill(x + 2, y + 24, x + w - 2, y + 25, 0x28FFFFFF);
        int rowY = y + 29;
        // На низких экранах строки сжимаются, чтобы всё поместилось.
        int rowH = Math.min(24, Math.max(18, (window.h() - 34) / 8));

        for (Module m : Module.values()) {
            if (m.category != selected) continue;
            Hud.Box box = new Hud.Box(x, rowY, w, rowH - 2);
            float hover = animate("h" + m.name(), box.contains(mx, my) ? 1f : 0f);
            float on = animate("o" + m.name(), m.on() ? 1f : 0f);
            Draw.round(c, box.x(), box.y(), box.w(), box.h(), 6, 0xFF000000 | Draw.mix(0x121214, 0x222226, hover));
            int textY = box.y() + (box.h() - 8) / 2;
            Draw.text(c, m.title, box.x() + 9, textY, 0xFF000000 | Draw.mix(0x8C8C92, 0xF5F5F5, on));

            int sw = box.x() + box.w() - 30, sy = box.y() + (box.h() - 12) / 2;
            int track = 0xFF000000 | Draw.mix(0x333338, Config.get().theme.color(0) & 0xFFFFFF, on);
            Draw.round(c, sw, sy, 22, 12, 6, track);
            int knob = on > 0.5f ? Draw.on(track) : Draw.WHITE;
            Draw.round(c, sw + 2 + Math.round(10 * on), sy + 2, 8, 8, 4, knob);
            buttons.add(new Button(box, m::toggle));
            rowY += rowH;
        }

        if (selected != Module.Category.VIEW) return;
        Config cfg = Config.get();
        rowY += 4;
        rowY = slider(c, x, rowY, w, "Длина прицела", cfg.crosshairSize, 1, 12, false,
                v -> cfg.crosshairSize = Math.round(v));
        rowY = slider(c, x, rowY, w, "Зазор прицела", cfg.crosshairGap, 0, 10, false,
                v -> cfg.crosshairGap = Math.round(v));
        rowY = slider(c, x, rowY, w, "Рука X", cfg.handX, -1, 1, true, v -> cfg.handX = v);
        rowY = slider(c, x, rowY, w, "Рука Y", cfg.handY, -1, 1, true, v -> cfg.handY = v);
        slider(c, x, rowY, w, "Рука Z", cfg.handZ, -1, 1, true, v -> cfg.handZ = v);
    }

    private int slider(DrawContext c, int x, int y, int w, String label, float value,
                       float min, float max, boolean decimals, Consumer<Float> setter) {
        String shown = decimals ? String.format(Locale.ROOT, "%.2f", value) : String.valueOf((int) value);
        Draw.text(c, label, x + 9, y + 4, Draw.GRAY);
        int tx = x + w / 2, tw = w / 2 - 36;
        float k = Math.max(0f, Math.min(1f, (value - min) / (max - min)));
        Draw.round(c, tx, y + 6, tw, 4, 2, 0xFF333338);
        Draw.round(c, tx, y + 6, Math.max(4, Math.round(tw * k)), 4, 2, Config.get().theme.color(0));
        Draw.round(c, tx + Math.round(tw * k) - 4, y + 4, 8, 8, 4, Draw.WHITE);
        Draw.text(c, shown, x + w - 28, y + 4, Draw.WHITE);
        sliders.add(new Slider(new Hud.Box(tx, y + 1, tw, 14), min, max, setter));
        return y + 18;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (Slider s : sliders) {
                if (s.box().contains(mx, my)) {
                    sliding = s;
                    s.set(mx);
                    return true;
                }
            }
            for (Button b : buttons) {
                if (b.box().contains(mx, my)) {
                    b.action().run();
                    Config.save();
                    return true;
                }
            }
        }
        if (window.contains(mx, my)) return true;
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
        if (sliding != null) {
            sliding.set(mx);
            return true;
        }
        if (dragging != null) {
            Config.get().positions.put(dragging.name(), new int[]{(int) mx - grabX, (int) my - grabY});
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        sliding = null;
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
