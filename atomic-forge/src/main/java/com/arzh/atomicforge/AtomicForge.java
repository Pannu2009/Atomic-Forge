package com.arzh.atomicforge;
import com.arzh.atomicforge.blockentity.AcceleratorComponentBlockEntity;
import com.arzh.atomicforge.blockentity.AcceleratorControllerBlockEntity;
import com.arzh.atomicforge.machine.PortHandlers;
import com.arzh.atomicforge.network.SelectRecipePayload;
import com.arzh.atomicforge.pipe.PipeActionPayload;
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
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import java.util.function.BooleanSupplier;
/**
 * Atomic Forge: standalone tech mod built on Atomic Core.
 * Phase 5: data-driven transmutation recipes + selection. No steam.
 */
@Mod(AtomicForge.ID)
public class AtomicForge {
    public static final String ID = "atomicforge";
    public AtomicForge(IEventBus bus, ModContainer container) {
        ModRegistries.register(bus); Phase7Registries.register(bus); ThermalFluids.register(bus);
        com.arzh.atomicforge.pipe.PipeRegistry.register(bus, container);
        container.registerConfig(ModConfig.Type.COMMON, AtomicForgeConfig.SPEC);
        container.registerConfig(ModConfig.Type.SERVER, AtomicForgeConfig.SERVER_SPEC);
        bus.addListener(this::capabilities);
        bus.addListener(this::payloads);
        // Recipe catalogue cache invalidation: datapack reload (the
        // listener runs in the reload's apply phase, after the recipe
        // manager), tag updates (tag inputs are expanded into the
        // cache), and client recipe sync.
        NeoForge.EVENT_BUS.addListener(AtomicForge::addReloadListeners);
        NeoForge.EVENT_BUS.addListener(
            (TagsUpdatedEvent e) -> RecipeCatalog.invalidate());
        // Client recipe sync swaps the RecipeManager instance, which
        // is the cache key, so no client-only event hook is needed.
        // Glass/interior/component breaks and placements anywhere in
        // a possible accelerator footprint request revalidation, so
        // breaking glass or obstructing the chamber unforms and
        // placing the final piece forms.
        NeoForge.EVENT_BUS.addListener(AtomicForge::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(AtomicForge::onBlockPlace);
        // Non-player structure changes (audit item 3): pistons and
        // explosions request revalidation immediately; anything
        // without an event (fluids, commands, other mods) is caught
        // by the controller's bounded integrity scan.
        NeoForge.EVENT_BUS.addListener(AtomicForge::onPistonPost);
        NeoForge.EVENT_BUS.addListener(AtomicForge::onExplosionDetonate);
        // Formation decisions deferred on unloaded chunks retry as
        // soon as a nearby chunk loads (audit item 2).
        NeoForge.EVENT_BUS.addListener(AtomicForge::onChunkLoad);
    }
    private static void addReloadListeners(AddReloadListenerEvent e) {
        e.addListener((ResourceManagerReloadListener)
            rm -> RecipeCatalog.invalidate());
    }
    private static void onBlockBreak(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof net.minecraft.world.level.Level level)
            AcceleratorControllerBlockEntity
                .notifyStructureBlockChanged(level, e.getPos());
    }
    private static void onBlockPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getLevel() instanceof net.minecraft.world.level.Level level) {
            AcceleratorControllerBlockEntity
                .notifyStructureBlockChanged(level, e.getPos());
            if (e.getPlacedBlock().getBlock()
                    instanceof com.arzh.atomicforge.block.AcceleratorComponentBlock b
                    && b.kind() == com.arzh.atomicforge.multiblock.ComponentKind.COIL
                    && e.getEntity() instanceof net.minecraft.world.entity.player.Player player)
                AcceleratorControllerBlockEntity.notifyCoilPlaced(level, e.getPos(), player);
        }
    }
    private static void onPistonPost(PistonEvent.Post e) {
        if (e.getLevel() instanceof net.minecraft.world.level.Level level) {
            // Moved blocks travel up to 12 positions from the piston
            // face (extension) or are pulled back toward it
            // (retraction); check the whole travel line.
            var positions = new java.util.ArrayList<net.minecraft.core.BlockPos>();
            for (int i = -1; i <= 13; i++)
                positions.add(e.getPos().relative(e.getDirection(), i));
            AcceleratorControllerBlockEntity
                .notifyStructureBlocksChanged(level, positions);
        }
    }
    private static void onExplosionDetonate(ExplosionEvent.Detonate e) {
        if (e.getLevel() instanceof net.minecraft.world.level.Level level)
            AcceleratorControllerBlockEntity
                .notifyStructureBlocksChanged(level, e.getAffectedBlocks());
    }
    private static void onChunkLoad(ChunkEvent.Load e) {
        // Fires before the chunk is FULL: the handler only sets
        // revalidation flags, validation itself defers candidates
        // whose footprints are still unloaded.
        if (e.getLevel() instanceof net.minecraft.world.level.Level level)
            AcceleratorControllerBlockEntity.notifyChunkLoaded(level,
                e.getChunk().getPos().x, e.getChunk().getPos().z);
    }
    /** Shared port gate: formed, loaded, revalidation not pending,
     *  still linked to this controller, port itself not broken. A
     *  handler cached by a pipe before the port broke or the
     *  structure unformed therefore transfers nothing afterwards,
     *  for fluid ports exactly as for item/energy ports. */
    private static BooleanSupplier portActive(
            com.arzh.atomicforge.blockentity.AcceleratorComponentBlockEntity be,
            AcceleratorControllerBlockEntity c) {
        return () -> c.isTransferActive() && !be.isRemoved()
            && be.controllerPos != null
            && be.controllerPos.equals(c.getBlockPos());
    }
    private void payloads(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(SelectRecipePayload.TYPE,
            SelectRecipePayload.STREAM_CODEC, SelectRecipePayload::handle)
            .playToServer(PipeActionPayload.TYPE,
                PipeActionPayload.STREAM_CODEC, PipeActionPayload::handle);
    }
    private void capabilities(RegisterCapabilitiesEvent e) { Phase7Registries.registerCapabilities(e);
        // Controller capabilities are direction-restricted exactly like the
        // ports (audit B6) and only transfer while formed (audit B1):
        // energy receive-only, items in to input slots / out of output
        // slots, fluid fill to input tank / drain from output tank.
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,
            ModRegistries.CONTROLLER_BE.get(), (be, side) ->
                PortHandlers.receiveOnly(be.state.energy, be::markTransferChanged,
                    be::isTransferActive));
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
            ModRegistries.CONTROLLER_BE.get(), (be, side) ->
                PortHandlers.controllerFluids(be.fluidInputHandler(), be.fluidOutputHandler(),
                    be::markTransferChanged, be::isTransferActive));
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
            ModRegistries.CONTROLLER_BE.get(), (be, side) ->
                PortHandlers.controllerItems(be.inventory, s -> validInput(be.getLevel(), s),
                    be::markTransferChanged, be::isTransferActive));
        // Ports delegate to the linked controller's shared state. The
        // handler is returned while linked; every transfer re-checks
        // portActive (formed, linked, not broken, no revalidation
        // pending), and formation/break changes invalidate capabilities
        // so pipes re-query instead of keeping a stale handler (B1).
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,
            ModRegistries.COMPONENT_BE.get(), (be, side) -> {
                AcceleratorControllerBlockEntity c = be.linkedController();
                return c != null && be.kind().name().equals("ENERGY_PORT")
                    ? PortHandlers.receiveOnly(c.state.energy, c::markTransferChanged,
                        portActive(be, c)) : null;
            });
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
            ModRegistries.COMPONENT_BE.get(), (be, side) -> {
                AcceleratorControllerBlockEntity c = be.linkedController();
                if (c == null) return null;
                return switch (be.kind()) {
                    case ITEM_INPUT_PORT -> PortHandlers.inputPort(c.inventory,
                        s -> validInput(c.getLevel(), s), c::markTransferChanged,
                        portActive(be, c), c::isInputLocked);
                    case ITEM_OUTPUT_PORT -> PortHandlers.extractOnly(c.inventory,
                        c::markTransferChanged, portActive(be, c));
                    default -> null;
                };
            });
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
            ModRegistries.COMPONENT_BE.get(), (be, side) -> {
                AcceleratorControllerBlockEntity c = be.linkedController();
                if (c == null) return null;
                return switch (be.kind()) {
                    case FLUID_INPUT_PORT -> PortHandlers.fillOnly(c.fluidInputHandler(),
                        c::markTransferChanged, portActive(be, c));
                    case FLUID_OUTPUT_PORT -> PortHandlers.drainOnly(c.fluidOutputHandler(),
                        c::markTransferChanged, portActive(be, c));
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
