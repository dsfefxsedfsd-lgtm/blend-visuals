package dev.blend;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.particle.BlockStateParticleEffect;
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
    private static double fallSpeed;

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
        if (onGround) {
            // Приземление после заметного падения поднимает крошку блока под ногами.
            if (Module.LAND_DUST.on() && !wasOnGround && fallSpeed < -0.35) land(mc, -fallSpeed);
            fallSpeed = 0;
        } else {
            fallSpeed = Math.min(fallSpeed, p.getVelocity().y);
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

    private static void land(MinecraftClient mc, double speed) {
        var p = mc.player;
        var ground = mc.world.getBlockState(p.getBlockPos().down());
        if (ground.isAir()) ground = mc.world.getBlockState(p.getBlockPos());
        if (ground.isAir()) return;
        var crumbs = new BlockStateParticleEffect(ParticleTypes.BLOCK, ground);
        var random = mc.world.random;
        int count = (int) Math.min(60, 15 + speed * 30);
        for (int i = 0; i < count; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double r = 0.2 + random.nextDouble() * 0.7;
            double x = p.getX() + Math.cos(a) * r, z = p.getZ() + Math.sin(a) * r;
            mc.world.addParticle(crumbs, x, p.getY() + 0.1, z, Math.cos(a), 0.4, Math.sin(a));
            if (i % 3 == 0) {
                mc.world.addParticle(ParticleTypes.POOF, x, p.getY() + 0.1, z,
                        Math.cos(a) * 0.06, 0.01, Math.sin(a) * 0.06);
            }
        }
    }

    public static void hit(MinecraftClient mc, Entity entity) {
        if (!Module.HIT_PARTICLES.on() || mc.world == null) return;
        double y = entity.getY() + entity.getHeight() * 0.6;
        var random = mc.world.random;
        // Разлетающиеся искры, осколки удара и редкие белые вспышки.
        for (int i = 0; i < 18; i++) {
            mc.world.addParticle(ParticleTypes.ELECTRIC_SPARK, entity.getX(), y, entity.getZ(),
                    random.nextGaussian() * 0.8, random.nextGaussian() * 0.8, random.nextGaussian() * 0.8);
            mc.world.addParticle(ParticleTypes.CRIT, entity.getX(), y, entity.getZ(),
                    random.nextGaussian() * 0.35, random.nextDouble() * 0.4, random.nextGaussian() * 0.35);
            if (i % 3 == 0) {
                mc.world.addParticle(ParticleTypes.END_ROD, entity.getX(), y, entity.getZ(),
                        random.nextGaussian() * 0.08, random.nextGaussian() * 0.08, random.nextGaussian() * 0.08);
            }
        }
    }
}
