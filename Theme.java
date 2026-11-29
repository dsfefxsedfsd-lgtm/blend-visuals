package dev.blend;

public enum Theme {
    MONO("Mono", 0xFFFFFF, 0x8A8A90),
    PULSE("Pulse", 0xFF4FA3, 0x8B5CF6),
    SYSTEM("System", 0x38BDF8, 0x2563EB),
    VORTEX("Vortex", 0xA855F7, 0x22D3EE),
    ALPHA("Alpha", 0xFFB020, 0xFF4D4D);

    public final String title;
    private final int first, second;

    Theme(String title, int first, int second) {
        this.title = title;
        this.first = first;
        this.second = second;
    }

    /** Переливающийся цвет темы; offset сдвигает фазу волны. */
    public int color(float offset) {
        double t = (System.currentTimeMillis() % 3000L) / 3000.0 + offset;
        float k = (float) (Math.sin(t * Math.PI * 2) * 0.5 + 0.5);
        return 0xFF000000 | Draw.mix(first, second, k);
    }
}
