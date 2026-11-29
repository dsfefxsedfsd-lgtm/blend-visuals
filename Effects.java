package dev.blend;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class Effects {
    private static final class Ring {
        final Vec3d center;
        int age;

        Ring(Vec3d center) {
            this.center = center;
        }
    }

    private static final List<Ring> RINGS = new ArrayList<>();
    private static ClientWorld lastWorld;
    private static boolean wasOnGround = true;
    private static float angle;

    private static DustParticleEffect dust(float offset, float scale) {
        return new DustParticleEffect(Config.get().theme.color(offset) & 0xFFFFFF, scale);
    }

    public static void tick(MinecraftClient mc) {
        if (mc.world != lastWorld) {
            lastWorld = mc.world;
            RINGS.clear();
        }
        var p = mc.player;
        if (p == null || mc.world == null || mc.isPaused()) return;

        boolean onGround = p.isOnGround();
        if (Module.JUMP_CIRCLE.on() && wasOnGround && !onGround && p.getVelocity().y > 0.1) {
            RINGS.add(new Ring(new Vec3d(p.getX(), p.prevY + 0.05, p.getZ())));
        }
        wasOnGround = onGround;

        for (Iterator<Ring> it = RINGS.iterator(); it.hasNext(); ) {
            Ring ring = it.next();
            ring.age++;
            double radius = 0.3 + ring.age * 0.18;
            for (int i = 0; i < 36; i++) {
                double a = Math.PI * 2 * i / 36;
                mc.world.addParticle(dust(i / 36f, 0.6f),
                        ring.center.x + Math.cos(a) * radius, ring.center.y,
                        ring.center.z + Math.sin(a) * radius, 0, 0, 0);
            }
            if (ring.age >= 8) it.remove();
        }

        boolean moving = Math.abs(p.getX() - p.prevX) + Math.abs(p.getZ() - p.prevZ) > 0.03;
        if (Module.TRAIL.on() && moving) {
            for (int i = 0; i < 3; i++) {
                double k = i / 3.0;
                mc.world.addParticle(dust(i * 0.1f, 0.9f),
                        p.prevX + (p.getX() - p.prevX) * k, p.getY() + 0.15,
                        p.prevZ + (p.getZ() - p.prevZ) * k, 0, 0, 0);
            }
        }

        // В первом лице орбита идёт ниже уровня глаз, чтобы не закрывать обзор.
        if (Module.AURA.on()) {
            angle += 0.3f;
            for (int i = 0; i < 2; i++) {
                double a = angle + Math.PI * i;
                double height = mc.options.getPerspective().isFirstPerson()
                        ? 0.2 : 1.0 + Math.sin(angle * 0.5) * 0.7;
                mc.world.addParticle(dust(i * 0.5f, 0.7f),
                        p.getX() + Math.cos(a) * 0.8, p.getY() + height,
                        p.getZ() + Math.sin(a) * 0.8, 0, 0, 0);
            }
        }
    }

    public static void hit(MinecraftClient mc, Entity entity) {
        if (!Module.HIT_PARTICLES.on() || mc.world == null) return;
        double y = entity.getY() + entity.getHeight() * 0.6;
        var random = mc.world.random;
        for (int i = 0; i < 14; i++) {
            mc.world.addParticle(ParticleTypes.END_ROD, entity.getX(), y, entity.getZ(),
                    random.nextGaussian() * 0.12, random.nextGaussian() * 0.12, random.nextGaussian() * 0.12);
            mc.world.addParticle(dust(i / 14f, 1.1f),
                    entity.getX() + random.nextGaussian() * 0.3, y + random.nextGaussian() * 0.3,
                    entity.getZ() + random.nextGaussian() * 0.3, 0, 0, 0);
        }
    }
}
