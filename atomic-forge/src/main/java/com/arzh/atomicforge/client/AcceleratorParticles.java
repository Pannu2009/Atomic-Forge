package com.arzh.atomicforge.client;

import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

/**
 * Client-only particle swarm inside the accelerator chamber: 24 idle,
 * 96 while processing. Each particle orbits the orb (tangential speed plus
 * an inward pull), stays outside the orb and bounces off the chamber walls.
 * Positions are relative to the chamber centre, stepped once per game tick
 * and interpolated between ticks. HologramRenderer does the drawing.
 */
public final class AcceleratorParticles {
    static final int IDLE = 24, PROCESSING = 96;

    /** One swarm. Must not reference its map key, so unloaded machines are freed. */
    static final class Swarm {
        final float[][] pos = new float[PROCESSING][3], prev = new float[PROCESSING][3];
        private final float[][] vel = new float[PROCESSING][3];
        private final Random random = new Random();
        private long lastTick;
        private float hx, hy;
        int count;

        private void seed(int i, float omega) {
            float radius = hy * (0.8f + random.nextFloat() * 0.6f);
            double angle = random.nextDouble() * Math.PI * 2;
            float[] p = pos[i], v = vel[i];
            p[0] = (float) Math.cos(angle) * radius;
            p[1] = (random.nextFloat() - 0.5f) * hy * 1.2f;
            p[2] = (float) Math.sin(angle) * radius;
            v[0] = -p[2] * omega;
            v[1] = (random.nextFloat() - 0.5f) * hy * omega * 0.6f;
            v[2] = p[0] * omega;
            System.arraycopy(p, 0, prev[i], 0, 3);
        }

        private void step(int i, float omega) {
            float[] p = pos[i], v = vel[i];
            System.arraycopy(p, 0, prev[i], 0, 3);
            float dist = (float) Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
            if (dist < 1.0e-4f) { seed(i, omega); return; }
            float nx = p[0] / dist, ny = p[1] / dist, nz = p[2] / dist;
            // Split velocity into radial and tangential parts.
            float radial = v[0] * nx + v[1] * ny + v[2] * nz;
            float tx = v[0] - radial * nx, ty = v[1] - radial * ny, tz = v[2] - radial * nz;
            float speed = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
            // Ease toward the orbit speed for this state (smooth spin up / down).
            float scale = speed < 1.0e-5f ? 1f : 1f + (omega * dist / speed - 1f) * 0.08f;
            radial = radial * 0.97f - omega * omega * dist;
            v[0] = tx * scale + radial * nx;
            v[1] = ty * scale + radial * ny;
            v[2] = tz * scale + radial * nz;
            for (int a = 0; a < 3; a++) p[a] += v[a];
            // Keep clear of the orb.
            float core = hy * 0.68f;
            float d = (float) Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
            if (d < core && d > 1.0e-4f) {
                float inward = (v[0] * p[0] + v[1] * p[1] + v[2] * p[2]) / d;
                for (int a = 0; a < 3; a++) {
                    if (inward < 0) v[a] -= 1.6f * inward * p[a] / d;
                    p[a] *= core / d;
                }
            }
            // Bounce off the chamber.
            for (int a = 0; a < 3; a++) {
                float limit = a == 1 ? hy : hx;
                if (Math.abs(p[a]) > limit) {
                    p[a] = Math.copySign(limit, p[a]);
                    v[a] = -v[a];
                }
            }
        }
    }

    private static final Map<Object, Swarm> SWARMS = new WeakHashMap<>();

    /** Advances the swarm owned by {@code owner} up to the given game tick. */
    static Swarm update(Object owner, long tick, boolean running, float halfWidth, float halfHeight) {
        Swarm s = SWARMS.computeIfAbsent(owner, k -> new Swarm());
        float omega = running ? 0.13f : 0.045f;
        float hx = halfWidth - 0.15f, hy = halfHeight - 0.12f;
        if (s.hx != hx || s.hy != hy) {
            s.hx = hx;
            s.hy = hy;
            s.count = 0;
            s.lastTick = tick;
        }
        int want = running ? PROCESSING : IDLE;
        for (int i = s.count; i < want; i++) s.seed(i, omega);
        s.count = want;
        // At most 5 catch-up ticks after the chamber has been out of view.
        long steps = Math.max(0, Math.min(5, tick - s.lastTick));
        s.lastTick = tick;
        for (long t = 0; t < steps; t++)
            for (int i = 0; i < s.count; i++) s.step(i, omega);
        return s;
    }

    private AcceleratorParticles() {}
}
