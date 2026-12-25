package com.arzh.atomicforge.client;

import com.arzh.atomicforge.pipe.PipeActionPayload;
import com.arzh.atomicforge.pipe.PipeExtractorBlockEntity;
import com.arzh.atomicforge.pipe.PipeLogic;
import com.arzh.atomicforge.pipe.PipeMenu;
import com.arzh.atomicforge.pipe.PipeTier;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Clean single-screen pipe settings (1.1.0 redo, original layout):
 * extracting-side chips on top, settings column left, filter grid
 * right. No nested tabs. Every click is a payload the server
 * re-validates; the screen redraws from the synced block entity and
 * rebuilds its buttons whenever the synced view changes, so server
 * replies are always visible.
 */
public class PipeScreen extends AbstractContainerScreen<PipeMenu> {
    private static final int CELL_X = 139, CELL_Y = 92;
    private Direction side;
    private boolean fluidFilterTab;
    private String builtSignature = "";

    public PipeScreen(PipeMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 220;
        imageHeight = 238;
        side = menu.initialSide();
        fluidFilterTab = !menu.kind.carries(PipeLogic.Resource.ITEM)
            && menu.kind.carries(PipeLogic.Resource.FLUID);
    }

    private PipeExtractorBlockEntity.SideView view() {
        return menu.be() == null ? null : menu.be().view(side);
    }

    private void send(PipeActionPayload.Action action, int index, String value) {
        PacketDistributor.sendToServer(new PipeActionPayload(
            menu.pos(), side.ordinal(), action.ordinal(), index, value));
    }

    @Override protected void init() {
        super.init();
        buildWidgets();
    }

    @Override protected void containerTick() {
        super.containerTick();
        List<Direction> sides = menu.extractSides();
        if (!sides.isEmpty() && !sides.contains(side)) side = sides.get(0);
        if (!signature().equals(builtSignature)) buildWidgets();
    }

    private String signature() {
        var v = view();
        return side + "|" + fluidFilterTab + "|" + menu.extractSides() + "|"
            + (v == null ? "none" : v.tier() + v.redstone().name()
                + v.distribution().name() + v.itemWhitelist()
                + v.fluidWhitelist() + v.itemFilter() + v.fluidFilter()
                + v.pendingItemCount() + v.pendingFluidAmount()
                + v.pendingEnergy());
    }

    private void buildWidgets() {
        builtSignature = signature();
        clearWidgets();
        List<Direction> sides = menu.extractSides();
        if (sides.isEmpty()) sides = List.of(side);
        int tabW = 204 / sides.size();
        for (int i = 0; i < sides.size(); i++) {
            Direction d = sides.get(i);
            Button b = Button.builder(Component.literal(
                    (d == side ? "> " : "") + capitalise(d.getName())),
                    btn -> { side = d; buildWidgets(); })
                .bounds(leftPos + 8 + i * tabW, topPos + 20, tabW - 2, 14)
                .build();
            addRenderableWidget(b);
        }
        var v = view();
        if (v == null) return;
        // Left: settings column.
        Button redstone = Button.builder(Component.literal(
                "Redstone: " + v.redstone().label),
                btn -> send(PipeActionPayload.Action.CYCLE_REDSTONE, 0, ""))
            .bounds(leftPos + 11, topPos + 74, 96, 14).build();
        redstone.active = v.tier().redstoneControl()
            || v.redstone() != PipeLogic.Redstone.IGNORE;
        addRenderableWidget(redstone);
        Button distribution = Button.builder(Component.literal(
                "Route: " + v.distribution().label),
                btn -> send(PipeActionPayload.Action.CYCLE_DISTRIBUTION, 0, ""))
            .bounds(leftPos + 11, topPos + 92, 96, 14).build();
        distribution.active = v.tier().distributionControl()
            || v.distribution() != PipeLogic.Distribution.ROUND_ROBIN;
        addRenderableWidget(distribution);
        Button remove = Button.builder(Component.literal("Remove upgrade"),
                btn -> send(PipeActionPayload.Action.REMOVE_UPGRADE, 0, ""))
            .bounds(leftPos + 11, topPos + 110, 96, 14).build();
        remove.active = v.tier() != PipeTier.NONE;
        addRenderableWidget(remove);
        // Right: filter type toggle + mode.
        boolean canItems = menu.kind.carries(PipeLogic.Resource.ITEM);
        boolean canFluids = menu.kind.carries(PipeLogic.Resource.FLUID);
        Button itemsBtn = Button.builder(Component.literal(
                (!fluidFilterTab ? "> " : "") + "Items"),
                btn -> { fluidFilterTab = false; buildWidgets(); })
            .bounds(leftPos + 117, topPos + 56, 44, 14).build();
        itemsBtn.active = canItems;
        addRenderableWidget(itemsBtn);
        Button fluidsBtn = Button.builder(Component.literal(
                (fluidFilterTab ? "> " : "") + "Fluids"),
                btn -> { fluidFilterTab = true; buildWidgets(); })
            .bounds(leftPos + 163, topPos + 56, 44, 14).build();
        fluidsBtn.active = canFluids;
        addRenderableWidget(fluidsBtn);
        boolean whitelist = fluidFilterTab ? v.fluidWhitelist() : v.itemWhitelist();
        Button mode = Button.builder(Component.literal(
                whitelist ? "Whitelist" : "Blacklist"),
                btn -> send(fluidFilterTab
                    ? PipeActionPayload.Action.TOGGLE_FLUID_MODE
                    : PipeActionPayload.Action.TOGGLE_ITEM_MODE, 0, ""))
            .bounds(leftPos + 117, topPos + 74, 90, 14).build();
        mode.active = fluidFilterTab ? canFluids : canItems;
        addRenderableWidget(mode);
    }

    private static String capitalise(String s) {
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    private boolean filterActive() {
        return fluidFilterTab
            ? menu.kind.carries(PipeLogic.Resource.FLUID)
            : menu.kind.carries(PipeLogic.Resource.ITEM);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (filterActive() && (button == 0 || button == 1)) {
            int col = (int) (mx - (leftPos + CELL_X)) / 18;
            int row = (int) (my - (topPos + CELL_Y)) / 18;
            if (mx >= leftPos + CELL_X && my >= topPos + CELL_Y
                    && col >= 0 && col < 3 && row >= 0 && row < 3) {
                ItemStack carried = menu.getCarried();
                String value = "";
                if (button == 0 && !carried.isEmpty())
                    value = fluidFilterTab
                        ? PipeExtractorBlockEntity.carriedFluidId(carried)
                        : PipeExtractorBlockEntity.itemId(carried);
                if (button == 1 || value.isEmpty() && carried.isEmpty()
                        || !value.isEmpty())
                    send(fluidFilterTab
                        ? PipeActionPayload.Action.SET_FLUID_FILTER
                        : PipeActionPayload.Action.SET_ITEM_FILTER,
                        row * 3 + col, value);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override protected void renderBg(GuiGraphics g, float partial,
            int mx, int my) {
        GuiTheme.window(g, leftPos, topPos, imageWidth, imageHeight);
        GuiTheme.card(g, leftPos + 6, topPos + 38, 104, 102);
        GuiTheme.card(g, leftPos + 112, topPos + 38, 102, 102);
        var v = view();
        GuiTheme.text(g, font, "Extract: " + capitalise(side.getName()),
            leftPos + 11, topPos + 42, 96, GuiTheme.CYAN);
        if (v != null) {
            GuiTheme.text(g, font, "Upgrade: " + capitalise(
                    v.tier().name().toLowerCase(Locale.ROOT)),
                leftPos + 11, topPos + 53, 96, GuiTheme.TEXT);
            GuiTheme.text(g, font, v.tier() == PipeTier.NONE
                    ? "No upgrade installed"
                    : v.tier().redstoneControl()
                        ? (v.tier().distributionControl() ? "" : "Route needs Improved+")
                        : "Redstone needs Basic+",
                leftPos + 11, topPos + 128, 96, GuiTheme.MUTED);
            String holding = holdingText(v);
            if (!holding.isEmpty())
                GuiTheme.text(g, font, holding, leftPos + 11,
                    topPos + 137, 96, GuiTheme.ORANGE);
            GuiTheme.text(g, font, "Filter", leftPos + 117,
                topPos + 42, 60, GuiTheme.CYAN);
            if (filterActive()) {
                List<String> entries = fluidFilterTab
                    ? v.fluidFilter() : v.itemFilter();
                for (int i = 0; i < PipeExtractorBlockEntity.FILTER_SLOTS; i++) {
                    int x = leftPos + CELL_X + (i % 3) * 18;
                    int y = topPos + CELL_Y + (i / 3) * 18;
                    GuiTheme.slot(g, x, y);
                    ItemStack ghost = ghostStack(entries.get(i));
                    if (!ghost.isEmpty()) g.renderItem(ghost, x, y);
                    else if (!entries.get(i).isEmpty())
                        GuiTheme.centred(g, font, "?", x + 8, y + 4, GuiTheme.CYAN);
                }
                GuiTheme.centred(g, font, fluidFilterTab
                        ? "Click cell: filled container"
                        : "Click cell: item on cursor",
                    leftPos + 163, topPos + 128, GuiTheme.MUTED);
                GuiTheme.centred(g, font, "Empty cursor clears",
                    leftPos + 163, topPos + 137, GuiTheme.MUTED);
            } else {
                GuiTheme.centred(g, font, "No filter for this pipe",
                    leftPos + 163, topPos + 100, GuiTheme.MUTED);
            }
        } else {
            GuiTheme.centred(g, font, "No extracting side - use the pipe wrench",
                leftPos + 110, topPos + 80, GuiTheme.MUTED);
        }
        GuiTheme.playerSlots(g, leftPos + PipeMenu.PLAYER_X,
            topPos + PipeMenu.PLAYER_Y);
    }

    private String holdingText(PipeExtractorBlockEntity.SideView v) {
        if (v.pendingItemCount() > 0)
            return "Holding " + v.pendingItemCount() + "x " + pretty(v.pendingItem());
        if (v.pendingFluidAmount() > 0)
            return "Holding " + v.pendingFluidAmount() + " mB " + pretty(v.pendingFluid());
        if (v.pendingEnergy() > 0)
            return "Holding " + v.pendingEnergy() + " FE";
        return "";
    }

    private static String pretty(String id) {
        int colon = id.indexOf(':');
        return (colon >= 0 ? id.substring(colon + 1) : id).replace('_', ' ');
    }

    private ItemStack ghostStack(String id) {
        if (id.isEmpty()) return ItemStack.EMPTY;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return ItemStack.EMPTY;
        if (!fluidFilterTab) {
            Item item = BuiltInRegistries.ITEM.get(rl);
            return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
        }
        Fluid fluid = BuiltInRegistries.FLUID.get(rl);
        Item bucket = fluid.getBucket();
        return bucket == Items.AIR ? ItemStack.EMPTY : new ItemStack(bucket);
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 5, GuiTheme.TEXT, false);
        g.drawString(font, playerInventoryTitle, PipeMenu.PLAYER_X,
            PipeMenu.PLAYER_Y - 11, GuiTheme.MUTED, false);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
        var v = view();
        if (v != null && filterActive()) {
            int col = (mx - (leftPos + CELL_X)) / 18;
            int row = (my - (topPos + CELL_Y)) / 18;
            if (mx >= leftPos + CELL_X && my >= topPos + CELL_Y
                    && col >= 0 && col < 3 && row >= 0 && row < 3) {
                String id = (fluidFilterTab
                    ? v.fluidFilter() : v.itemFilter()).get(row * 3 + col);
                if (!id.isEmpty())
                    g.renderTooltip(font, Component.literal(
                        pretty(id) + " (" + id + ")"), mx, my);
            }
        }
    }
}
