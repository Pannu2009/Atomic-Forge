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
 * Phase 4: energy + processing, Creative Energy Injector, JEI recipes. No steam.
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
        // Controller capabilities are direction-restricted exactly like the
        // ports (audit B6) and only transfer while formed (audit B1):
        // energy receive-only, items in to input slots / out of output
        // slots, fluid fill to input tank / drain from output tank.
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,
            ModRegistries.CONTROLLER_BE.get(), (be, side) ->
                PortHandlers.receiveOnly(be.state.energy, be::markTransferChanged,
                    () -> be.state.formed));
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
            ModRegistries.CONTROLLER_BE.get(), (be, side) ->
                PortHandlers.controllerFluids(be.state.inputTank, be.state.outputTank,
                    be::markTransferChanged, () -> be.state.formed));
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
            ModRegistries.CONTROLLER_BE.get(), (be, side) ->
                PortHandlers.controllerItems(be.inventory, AtomicForge::validInput,
                    be::markTransferChanged, () -> be.state.formed));
        // Ports delegate to the linked controller's shared state. The
        // handler is returned while linked; every transfer re-checks the
        // formed state, and formation changes invalidate capabilities so
        // pipes re-query instead of keeping a stale handler (audit B1).
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,
            ModRegistries.COMPONENT_BE.get(), (be, side) -> {
                AcceleratorControllerBlockEntity c = be.linkedController();
                return c != null && be.kind().name().equals("ENERGY_PORT")
                    ? PortHandlers.receiveOnly(c.state.energy, c::markTransferChanged,
                        () -> c.state.formed) : null;
            });
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
            ModRegistries.COMPONENT_BE.get(), (be, side) -> {
                AcceleratorControllerBlockEntity c = be.linkedController();
                if (c == null) return null;
                return switch (be.kind()) {
                    case ITEM_INPUT_PORT -> PortHandlers.inputPort(c.inventory,
                        AtomicForge::validInput, c::markTransferChanged,
                        () -> c.state.formed);
                    case ITEM_OUTPUT_PORT -> PortHandlers.extractOnly(c.inventory,
                        c::markTransferChanged, () -> c.state.formed);
                    default -> null;
                };
            });
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
            ModRegistries.COMPONENT_BE.get(), (be, side) -> {
                AcceleratorControllerBlockEntity c = be.linkedController();
                if (c == null) return null;
                return switch (be.kind()) {
                    case FLUID_INPUT_PORT -> PortHandlers.fillOnly(c.state.inputTank,
                        c::markTransferChanged, () -> c.state.formed);
                    case FLUID_OUTPUT_PORT -> PortHandlers.drainOnly(c.state.outputTank,
                        c::markTransferChanged, () -> c.state.formed);
                    default -> null;
                };
            });
    }
    public static boolean validInput(net.minecraft.world.item.ItemStack stack) {
        return AcceleratorRecipe.validInputItems().contains(
            BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }
}
