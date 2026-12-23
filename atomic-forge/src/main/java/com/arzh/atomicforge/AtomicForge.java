package com.arzh.atomicforge;
import com.arzh.atomicforge.registry.ModRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
/** Atomic Forge: standalone tech mod built on Atomic Core. Phase 1 foundation. */
@Mod(AtomicForge.ID)
public class AtomicForge {
    public static final String ID = "atomicforge";
    public AtomicForge(IEventBus bus, ModContainer container) {
        ModRegistries.register(bus);
        container.registerConfig(ModConfig.Type.COMMON, AtomicForgeConfig.SPEC);
        bus.addListener(this::capabilities);
    }
    private void capabilities(RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,
            ModRegistries.CONTROLLER_BE.get(), (be, side) -> be.state.energy);
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
            ModRegistries.CONTROLLER_BE.get(), (be, side) -> be.state.inputTank);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
            ModRegistries.CONTROLLER_BE.get(), (be, side) -> be.inventory);
    }
}
