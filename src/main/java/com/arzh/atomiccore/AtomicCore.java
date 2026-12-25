package com.arzh.atomiccore;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
/**
 * Atomic Core: reusable NeoForge machine/multiblock library.
 * Library only: registers no blocks, items or creative tabs.
 * Other mods depend on the classes under api/, multiblock/,
 * machine/ and client/.
 */
@Mod(AtomicCore.ID)
public class AtomicCore {
    public static final String ID="atomiccore";
    public static final String VERSION="1.0.1";
    public AtomicCore(IEventBus bus){
    }
}
