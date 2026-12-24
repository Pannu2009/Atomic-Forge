package com.arzh.atomicforge;
import com.arzh.atomicforge.blockentity.AcceleratorComponentBlockEntity;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.machine.PortHandlers;
import com.arzh.atomicforge.network.SelectRecipePayload;
import com.arzh.atomicforge.recipe.RecipeCatalog;
import com.arzh.atomicforge.registry.ModRegistries;
import com.arzh.atomicforge.registry.Phase7Registries;
import com.arzh.atomicforge.fluid.ThermalFluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
/**
 * Atomic Forge: standalone tech mod built on Atomic Core.
 * Phase 5: data-driven transmutation recipes + selection. No steam.
 */
@Mod(AtomicForge.ID)
public class AtomicForge {
    public static final String ID = "atomicforge";
    public AtomicForge(IEventBus bus, ModContainer container) {
        ModRegistries.register(bus); Phase7Registries.register(bus); ThermalFluids.register(bus);
        container.registerConfig(ModConfig.Type.COMMON, AtomicForgeConfig.SPEC);
        container.registerConfig(ModConfig.Type.SERVER, AtomicForgeConfig.SERVER_SPEC);
        bus.addListener(this::capabilities);
        bus.addListener(this::payloads);
    }
    private void payloads(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(SelectRecipePayload.TYPE,
            SelectRecipePayload.STREAM_CODEC, SelectRecipePayload::handle);
    }
    private void capabilities(RegisterCapabilitiesEvent e) { Phase7Registries.registerCapabilities(e);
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
                PortHandlers.controllerFluids(be.fluidInputHandler(), be.fluidOutputHandler(),
                    be::markTransferChanged, () -> be.state.formed));
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
            ModRegistries.CONTROLLER_BE.get(), (be, side) ->
                PortHandlers.controllerItems(be.inventory, s -> validInput(be.getLevel(), s),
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
                        () -> c.state.formed && be.controllerPos!=null && be.controllerPos.equals(c.getBlockPos()) && !be.isRemoved() && !c.isRemoved()) : null;
            });
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
            ModRegistries.COMPONENT_BE.get(), (be, side) -> {
                AcceleratorControllerBlockEntity c = be.linkedController();
                if (c == null) return null;
                return switch (be.kind()) {
                    case ITEM_INPUT_PORT -> PortHandlers.inputPort(c.inventory,
                        s -> validInput(c.getLevel(), s), c::markTransferChanged,
                        () -> c.state.formed && be.controllerPos!=null && be.controllerPos.equals(c.getBlockPos()), c::isInputLocked);
                    case ITEM_OUTPUT_PORT -> PortHandlers.extractOnly(c.inventory,
                        c::markTransferChanged, () -> c.state.formed && be.controllerPos!=null && be.controllerPos.equals(c.getBlockPos()));
                    default -> null;
                };
            });
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
            ModRegistries.COMPONENT_BE.get(), (be, side) -> {
                AcceleratorControllerBlockEntity c = be.linkedController();
                if (c == null) return null;
                return switch (be.kind()) {
                    case FLUID_INPUT_PORT -> PortHandlers.fillOnly(c.fluidInputHandler(),
                        c::markTransferChanged, () -> c.state.formed);
                    case FLUID_OUTPUT_PORT -> PortHandlers.drainOnly(c.fluidOutputHandler(),
                        c::markTransferChanged, () -> c.state.formed);
                    default -> null;
                };
            });
    }
    /** Valid recipe ingredient per the datapack catalogue (server truth,
     *  synced copy on clients). */
    public static boolean validInput(net.minecraft.world.level.Level level,
            net.minecraft.world.item.ItemStack stack) {
        return RecipeCatalog.validInput(level, stack);
    }
}
