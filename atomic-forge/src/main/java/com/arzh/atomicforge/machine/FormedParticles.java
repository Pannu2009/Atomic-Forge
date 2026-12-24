package com.arzh.atomicforge.machine;
// Phase 7 snippet - NOT compiled. Copy into src/main/java/com/arzh/atomicforge/machine/
import com.arzh.atomicforge.AtomicForgeConfig;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * Red particle flash when a ring FORMS: 1.5s by default (30 ticks),
 * config-gated. Server-side sendParticles so every nearby player sees
 * it; no custom particle type / packet needed.
 *
 * Cost control: a 16x16 has 512 cells, so each spawn burst touches only
 * a rotating subset (default 64 positions) instead of one packet per
 * cell. Over 30 ticks at interval 3 that's 10 bursts x 64 = 640
 * particles, spread across the whole structure.
 *
 * Hooks (see INTEGRATION.md):
 *  - AcceleratorControllerBlockEntity.revalidate(): on the
 *    !wasFormed -> formed transition call start(linkedCells).
 *  - machineTick(): call tick(level) every tick while active.
 *  - unform/break: call stop() so a broken ring doesn't keep flashing.
 */
public final class FormedParticles {
    private static final DustParticleOptions RED_DUST =
        new DustParticleOptions(new Vector3f(1.0f, 0.15f, 0.15f), 1.0f);
    private List<BlockPos> cells = List.of();
    private int ticksLeft;
    private int cursor;

    public void start(List<BlockPos> componentCells) {
        if (!AtomicForgeConfig.FORMED_PARTICLES_ENABLED.get()) return;
        cells = List.copyOf(componentCells);
        ticksLeft = AtomicForgeConfig.FORMED_PARTICLE_DURATION_TICKS.get();
        cursor = 0;
    }
    public void stop() { ticksLeft = 0; cells = List.of(); }
    public boolean active() { return ticksLeft > 0; }

    public void tick(Level level) {
        if (ticksLeft <= 0 || cells.isEmpty()) return;
        ticksLeft--;
        if (!(level instanceof ServerLevel server)) return;
        int interval = Math.max(1,
            AtomicForgeConfig.FORMED_PARTICLE_INTERVAL_TICKS.get());
        if (ticksLeft % interval != 0) return;
        int perBurst = Math.min(cells.size(),
            AtomicForgeConfig.FORMED_PARTICLE_POSITIONS_PER_BURST.get());
        int perPos = AtomicForgeConfig.FORMED_PARTICLES_PER_POSITION.get();
        for (int i = 0; i < perBurst; i++) {
            BlockPos p = cells.get(cursor);
            cursor = (cursor + 1) % cells.size();
            server.sendParticles(RED_DUST,
                p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                perPos, 0.35, 0.35, 0.35, 0.0);
        }
    }
}
