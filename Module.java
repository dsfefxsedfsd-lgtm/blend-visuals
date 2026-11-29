package dev.blend;

public enum Module {
    WATERMARK("Ватермарка", Category.HUD, true, 6, 6),
    MODULE_LIST("Список модулей", Category.HUD, true, -1, 6),
    INFO("Инфо-панель", Category.HUD, true, 6, 28),
    KEYSTROKES("Клавиши и CPS", Category.HUD, true, 6, 90),
    TARGET_HUD("Панель цели", Category.HUD, true, -1, -1),
    POTIONS("Эффекты зелий", Category.HUD, true, 6, 180),
    ARMOR("Броня", Category.HUD, true, -1, -1),
    NOTIFICATIONS("Уведомления", Category.HUD, true, -1, -1),

    JUMP_CIRCLE("Круг прыжка", Category.EFFECTS, true, 0, 0),
    TRAIL("След за игроком", Category.EFFECTS, false, 0, 0),
    HIT_PARTICLES("Частицы удара", Category.EFFECTS, true, 0, 0),
    AURA("Орбита вокруг игрока", Category.EFFECTS, false, 0, 0),
    LAND_DUST("Пыль при приземлении", Category.EFFECTS, true, 0, 0),

    CROSSHAIR("Свой прицел", Category.VIEW, true, 0, 0),
    VIEW_MODEL("Положение рук", Category.VIEW, false, 0, 0);

    public enum Category {
        HUD("Интерфейс"), EFFECTS("Эффекты"), VIEW("Вид");

        public final String title;

        Category(String title) {
            this.title = title;
        }
    }

    public final String title;
    public final Category category;
    public final boolean enabledByDefault;
    /** -1 означает «позиция вычисляется от размера экрана». */
    public final int defaultX, defaultY;

    Module(String title, Category category, boolean enabledByDefault, int x, int y) {
        this.title = title;
        this.category = category;
        this.enabledByDefault = enabledByDefault;
        this.defaultX = x;
        this.defaultY = y;
    }

    public boolean on() {
        return Config.get().enabled.getOrDefault(name(), enabledByDefault);
    }

    public void toggle() {
        boolean next = !on();
        Config.get().enabled.put(name(), next);
        Hud.notify(title + (next ? " включён" : " выключен"));
        Config.save();
    }
}
