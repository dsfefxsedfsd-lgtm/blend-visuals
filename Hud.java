package dev.blend;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.EntityHitResult;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

public final class Hud {
    /** Границы нарисованного элемента — нужны для перетаскивания в меню. */
    public record Box(int x, int y, int w, int h) {
        public boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public static final java.util.Map<Module, Box> BOXES = new java.util.EnumMap<>(Module.class);

    private record Note(String text, long created) {}

    private static final Deque<Note> NOTES = new ArrayDeque<>();
    private static final Deque<Long> LEFT = new ArrayDeque<>();
    private static final Deque<Long> RIGHT = new ArrayDeque<>();
    private static boolean leftWasDown, rightWasDown;
    private static LivingEntity target;
    private static long targetSeen;
    private static float shownHealth;
    private static long lastFrame = System.currentTimeMillis();

    public static void notify(String text) {
        NOTES.addLast(new Note(text, System.currentTimeMillis()));
        while (NOTES.size() > 4) NOTES.removeFirst();
    }

    public static void render(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BOXES.clear();
        if (mc.player == null || mc.world == null || mc.options.hudHidden
                || mc.getDebugHud().shouldShowDebugHud()) return;

        long now = System.currentTimeMillis();
        float dt = Math.min((now - lastFrame) / 1000f, 0.1f);
        lastFrame = now;
        int sw = c.getScaledWindowWidth();
        int sh = c.getScaledWindowHeight();

        if (Module.WATERMARK.on()) watermark(c, mc);
        if (Module.MODULE_LIST.on()) moduleList(c, sw);
        if (Module.INFO.on()) info(c, mc);
        if (Module.KEYSTROKES.on()) keystrokes(c, mc, now);
        if (Module.TARGET_HUD.on()) targetHud(c, mc, now, dt, sw, sh);
        if (Module.POTIONS.on()) potions(c, mc);
        if (Module.ARMOR.on()) armor(c, mc, sw, sh);
        if (Module.NOTIFICATIONS.on()) notifications(c, now, sw, sh);
        if (Module.CROSSHAIR.on() && mc.options.getPerspective().isFirstPerson()) crosshair(c, sw, sh);
    }

    /** Сохраняет позицию в пределах экрана и регистрирует рамку элемента. */
    private static Box place(DrawContext c, Module m, int dx, int dy, int w, int h) {
        int[] p = Config.get().positions.get(m.name());
        int x = p != null && p.length == 2 ? p[0] : dx;
        int y = p != null && p.length == 2 ? p[1] : dy;
        x = Math.max(0, Math.min(x, c.getScaledWindowWidth() - w));
        y = Math.max(0, Math.min(y, c.getScaledWindowHeight() - h));
        Box box = new Box(x, y, w, h);
        BOXES.put(m, box);
        return box;
    }

    private static void watermark(DrawContext c, MinecraftClient mc) {
        String name = "BLEND";
        String rest = "  " + mc.getSession().getUsername() + "  |  " + mc.getCurrentFps() + " fps";
        int w = Draw.width(name) + Draw.width(rest) + 12;
        Box b = place(c, Module.WATERMARK, Module.WATERMARK.defaultX, Module.WATERMARK.defaultY, w, 17);
        Draw.panel(c, b.x(), b.y(), b.w(), b.h());
        int x = b.x() + 6;
        for (int i = 0; i < name.length(); i++) {
            String letter = String.valueOf(name.charAt(i));
            Draw.text(c, letter, x, b.y() + 5, Config.get().theme.color(i * 0.08f));
            x += Draw.width(letter);
        }
        Draw.text(c, rest, x, b.y() + 5, Draw.WHITE);
    }

    private static void moduleList(DrawContext c, int sw) {
        List<String> names = new ArrayList<>();
        for (Module m : Module.values()) {
            if (m.on() && m != Module.MODULE_LIST) names.add(m.title);
        }
        if (names.isEmpty()) return;
        names.sort(Comparator.comparingInt(Draw::width).reversed());
        int w = Draw.width(names.get(0)) + 10;
        Box b = place(c, Module.MODULE_LIST, sw - w - 4, Module.MODULE_LIST.defaultY, w, names.size() * 12);
        boolean alignRight = b.x() + w / 2 > sw / 2;
        for (int i = 0; i < names.size(); i++) {
            int rowW = Draw.width(names.get(i)) + 10;
            int x = alignRight ? b.x() + w - rowW : b.x();
            int y = b.y() + i * 12;
            int color = Config.get().theme.color(i * 0.06f);
            c.fill(x, y, x + rowW, y + 12, Draw.BG);
            int bar = alignRight ? x + rowW - 2 : x;
            c.fill(bar, y, bar + 2, y + 12, color);
            Draw.text(c, names.get(i), x + 4, y + 2, color);
        }
    }

    private static void info(DrawContext c, MinecraftClient mc) {
        var p = mc.player;
        PlayerListEntry entry = mc.getNetworkHandler() == null ? null
                : mc.getNetworkHandler().getPlayerListEntry(p.getUuid());
        double dx = p.getX() - p.prevX, dz = p.getZ() - p.prevZ;
        String[] lines = {
                String.format(Locale.ROOT, "XYZ  %.1f  %.1f  %.1f", p.getX(), p.getY(), p.getZ()),
                String.format(Locale.ROOT, "Скорость  %.2f б/с", Math.sqrt(dx * dx + dz * dz) * 20),
                "Пинг  " + (entry == null ? 0 : entry.getLatency()) + " мс"
        };
        int w = 0;
        for (String s : lines) w = Math.max(w, Draw.width(s));
        Box b = place(c, Module.INFO, Module.INFO.defaultX, Module.INFO.defaultY, w + 12, lines.length * 11 + 8);
        Draw.panel(c, b.x(), b.y(), b.w(), b.h());
        for (int i = 0; i < lines.length; i++) {
            Draw.text(c, lines[i], b.x() + 6, b.y() + 6 + i * 11, Draw.WHITE);
        }
    }

    private static void keystrokes(DrawContext c, MinecraftClient mc, long now) {
        var o = mc.options;
        boolean left = o.attackKey.isPressed(), right = o.useKey.isPressed();
        if (left && !leftWasDown) LEFT.addLast(now);
        if (right && !rightWasDown) RIGHT.addLast(now);
        leftWasDown = left;
        rightWasDown = right;
        while (!LEFT.isEmpty() && now - LEFT.peekFirst() > 1000) LEFT.removeFirst();
        while (!RIGHT.isEmpty() && now - RIGHT.peekFirst() > 1000) RIGHT.removeFirst();

        Box b = place(c, Module.KEYSTROKES, Module.KEYSTROKES.defaultX, Module.KEYSTROKES.defaultY, 64, 80);
        int x = b.x(), y = b.y();
        key(c, o.forwardKey, "W", x + 22, y, 20);
        key(c, o.leftKey, "A", x, y + 22, 20);
        key(c, o.backKey, "S", x + 22, y + 22, 20);
        key(c, o.rightKey, "D", x + 44, y + 22, 20);
        key(c, o.attackKey, "L " + LEFT.size(), x, y + 44, 31);
        key(c, o.useKey, "R " + RIGHT.size(), x + 33, y + 44, 31);
        key(c, o.jumpKey, "———", x, y + 66, 64, 14);
    }

    private static void key(DrawContext c, KeyBinding k, String label, int x, int y, int w) {
        key(c, k, label, x, y, w, 20);
    }

    private static void key(DrawContext c, KeyBinding k, String label, int x, int y, int w, int h) {
        boolean down = k.isPressed();
        Draw.round(c, x, y, w, h, 4, down ? Config.get().theme.color(x / 150f) : Draw.BG);
        int textColor = down ? Draw.on(Config.get().theme.color(x / 150f)) : Draw.WHITE;
        Draw.text(c, label, x + (w - Draw.width(label)) / 2, y + (h - 8) / 2, textColor);
    }

    private static void targetHud(DrawContext c, MinecraftClient mc, long now, float dt, int sw, int sh) {
        // Только то, на что игрок сам навёл прицел: никакого поиска целей и сквозь стены.
        if (mc.crosshairTarget instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity living && !living.isInvisible()) {
            if (living != target) shownHealth = living.getHealth();
            target = living;
            targetSeen = now;
        }
        boolean preview = mc.currentScreen instanceof MenuScreen;
        boolean visible = target != null && target.isAlive() && !target.isInvisible()
                && target.getWorld() == mc.world && now - targetSeen < 1500;
        if (!visible) target = null;
        LivingEntity shown = visible ? target : preview ? mc.player : null;
        if (shown == null) return;

        float health = shown.getHealth(), max = Math.max(1f, shown.getMaxHealth());
        if (!visible) shownHealth = health;
        shownHealth += (health - shownHealth) * Math.min(1f, dt * 8f);

        String name = shown.getName().getString();
        int w = Math.max(130, Draw.width(name) + 16);
        Box b = place(c, Module.TARGET_HUD, sw / 2 + 20, sh / 2 + 20, w, 36);
        Draw.panel(c, b.x(), b.y(), b.w(), b.h());
        Draw.text(c, name, b.x() + 8, b.y() + 6, Draw.WHITE);
        Draw.text(c, String.format(Locale.ROOT, "%.1f HP", health), b.x() + 8, b.y() + 17, Draw.GRAY);
        int barW = w - 16;
        int filled = (int) (barW * Math.max(0f, Math.min(1f, shownHealth / max)));
        Draw.round(c, b.x() + 8, b.y() + 28, barW, 4, 2, 0xFF2A2A38);
        if (filled > 0) Draw.gradientLine(c, b.x() + 8, b.y() + 28, filled, 4);
    }

    private static void potions(DrawContext c, MinecraftClient mc) {
        List<String> lines = new ArrayList<>();
        for (StatusEffectInstance e : mc.player.getStatusEffects()) {
            int seconds = e.getDuration() / 20;
            String time = e.isInfinite() ? "∞" : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
            lines.add(e.getEffectType().value().getName().getString()
                    + " " + (e.getAmplifier() + 1) + "  " + time);
        }
        if (lines.isEmpty()) return;
        int w = 0;
        for (String s : lines) w = Math.max(w, Draw.width(s));
        Box b = place(c, Module.POTIONS, Module.POTIONS.defaultX, Module.POTIONS.defaultY, w + 12, lines.size() * 11 + 8);
        Draw.panel(c, b.x(), b.y(), b.w(), b.h());
        for (int i = 0; i < lines.size(); i++) {
            Draw.text(c, lines.get(i), b.x() + 6, b.y() + 6 + i * 11, Draw.WHITE);
        }
    }

    private static void armor(DrawContext c, MinecraftClient mc, int sw, int sh) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        Box b = place(c, Module.ARMOR, sw / 2 + 98, sh - 26, 80, 22);
        Draw.panel(c, b.x(), b.y(), b.w(), b.h());
        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = mc.player.getEquippedStack(slots[i]);
            if (stack.isEmpty()) continue;
            int x = b.x() + 3 + i * 19;
            c.drawItem(stack, x, b.y() + 3);
            c.drawStackOverlay(mc.textRenderer, stack, x, b.y() + 3);
        }
    }

    private static void notifications(DrawContext c, long now, int sw, int sh) {
        NOTES.removeIf(n -> now - n.created() > 2500);
        int y = sh - 50;
        for (Note n : NOTES) {
            long age = now - n.created();
            float in = Math.min(1f, age / 200f);
            float out = Math.min(1f, (2500 - age) / 200f);
            float k = Math.max(0f, Math.min(in, out));
            int w = Draw.width(n.text()) + 16;
            int x = sw - (int) ((w + 6) * k);
            Draw.panel(c, x, y, w, 18);
            Draw.text(c, n.text(), x + 8, y + 5, Draw.WHITE);
            y -= 22;
        }
    }

    private static void crosshair(DrawContext c, int sw, int sh) {
        int cx = sw / 2, cy = sh / 2;
        int size = Config.get().crosshairSize, gap = Config.get().crosshairGap;
        int color = Config.get().theme.color(0);
        c.fill(cx - gap - size, cy, cx - gap, cy + 1, color);
        c.fill(cx + gap + 1, cy, cx + gap + size + 1, cy + 1, color);
        c.fill(cx, cy - gap - size, cx + 1, cy - gap, color);
        c.fill(cx, cy + gap + 1, cx + 1, cy + gap + size + 1, color);
        c.fill(cx, cy, cx + 1, cy + 1, Draw.WHITE);
    }
}
