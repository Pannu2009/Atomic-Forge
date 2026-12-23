package com.arzh.atomicforge;
import com.arzh.atomicforge.blockentity.AcceleratorComponentBlockEntity;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.machine.PortHandlers;
import com.arzh.atomicforge.recipe.AcceleratorRecipe;
import com.arzh.atomicforge.registry.ModRegistries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
/**
 * Atomic Forge: standalone tech mod built on Atomic Core.
 * Phase 3: functional 7x7 accelerator (ports, processing, recipes).
 */
@Mod(AtomicForge.ID)
public class AtomicForge {
    public static final String ID = "atomicforge";
    public AtomicForge(IEventBus bus, ModContainer container) {
        ModRegistries.register(bus);
        container.registerConfig(ModConfig.Type.COMMON, AtomicForgeConfig.SPEC);
        bus.addListener(this::capabilities);
    }
    private void capabilities(RegisterCapabilitiesEvent e) {
        // Controller exposes the shared state directly.
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,
            ModRegistries.CONTROLLER_BE.get(), (be, side) -> be.state.energy);
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
            ModRegistries.CONTROLLER_BE.get(), (be, side) -> be.state.inputTank);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
            ModRegistries.CONTROLLER_BE.get(), (be, side) -> be.inventory);
        // Ports delegate to the linked controller's shared state, direction
        // restricted, and only while the structure is formed.
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,
            ModRegistries.COMPONENT_BE.get(), (be, side) -> {
                AcceleratorControllerBlockEntity c = formed(be);
                return c != null && be.kind().name().equals("ENERGY_PORT")
                    ? PortHandlers.receiveOnly(c.state.energy) : null;
            });
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
            ModRegistries.COMPONENT_BE.get(), (be, side) -> {
                AcceleratorControllerBlockEntity c = formed(be);
                if (c == null) return null;
                return switch (be.kind()) {
                    case ITEM_INPUT_PORT -> PortHandlers.insertOnly(c.inventory, 0, 2,
                        stack -> AcceleratorRecipe.validInputItems().contains(
                            BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()));
                    case ITEM_OUTPUT_PORT -> PortHandlers.extractOnly(c.inventory, 2, 4);
                    default -> null;
                };
            });
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
            ModRegistries.COMPONENT_BE.get(), (be, side) -> {
                AcceleratorControllerBlockEntity c = formed(be);
                if (c == null) return null;
                return switch (be.kind()) {
                    case FLUID_INPUT_PORT -> PortHandlers.fillOnly(c.state.inputTank);
                    case FLUID_OUTPUT_PORT -> PortHandlers.drainOnly(c.state.outputTank);
                    default -> null;
                };
            });
    }
    private static AcceleratorControllerBlockEntity formed(
            AcceleratorComponentBlockEntity be) {
        AcceleratorControllerBlockEntity c = be.linkedController();
        return c != null && c.state.formed ? c : null;
    }
}
