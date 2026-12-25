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
 * Tabbed pipe settings: one tab per extracting face, then Settings /
 * Items / Fluids tabs for that face. Filter cells are ghost entries:
 * click a cell with an item (or a filled container, for fluids) on
 * the cursor to set it, click with an empty cursor or right-click
 * to clear it. Nothing here changes state locally; every click is a
 * payload the server re-validates, and the screen redraws from the
 * synced block entity.
 */
public class PipeScreen extends AbstractContainerScreen<PipeMenu> {
    private enum Section { SETTINGS, ITEMS, FLUIDS }

    private static final int CELL_X = 83, CELL_Y = 77;
    private Direction side;
    private Section section = Section.SETTINGS;
    private String builtSignature = "";

    public PipeScreen(PipeMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 220;
        imageHeight = 238;
        side = menu.initialSide();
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
        return side + "|" + section + "|" + menu.extractSides() + "|"
            + (v == null ? "none" : v.tier() + v.redstone().name()
                + v.distribution().name() + v.itemWhitelist()
                + v.fluidWhitelist());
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
        Section[] sections = Section.values();
        String[] labels = {"Settings", "Items", "Fluids"};
        for (int i = 0; i < sections.length; i++) {
            Section s = sections[i];
            Button b = Button.builder(Component.literal(
                    (s == section ? "> " : "") + labels[i]),
                    btn -> { section = s; buildWidgets(); })
                .bounds(leftPos + 8 + i * 68, topPos + 38, 66, 14).build();
            b.active = s == Section.SETTINGS
                || s == Section.ITEMS && menu.kind.carries(PipeLogic.Resource.ITEM)
                || s == Section.FLUIDS && menu.kind.carries(PipeLogic.Resource.FLUID);
            addRenderableWidget(b);
        }
        var v = view();
        if (v == null) return;
        if (section == Section.SETTINGS) {
            Button redstone = Button.builder(Component.literal(
                    "Redstone: " + v.redstone().label),
                    btn -> send(PipeActionPayload.Action.CYCLE_REDSTONE, 0, ""))
                .bounds(leftPos + 40, topPos + 70, 140, 14).build();
            redstone.active = v.tier().redstoneControl()
                || v.redstone() != PipeLogic.Redstone.IGNORE;
            addRenderableWidget(redstone);
            Button distribution = Button.builder(Component.literal(
                    "Distribution: " + v.distribution().label),
                    btn -> send(PipeActionPayload.Action.CYCLE_DISTRIBUTION, 0, ""))
                .bounds(leftPos + 40, topPos + 87, 140, 14).build();
            distribution.active = v.tier().distributionControl()
                || v.distribution() != PipeLogic.Distribution.ROUND_ROBIN;
            addRenderableWidget(distribution);
            Button remove = Button.builder(Component.literal("Remove upgrade"),
                    btn -> send(PipeActionPayload.Action.REMOVE_UPGRADE, 0, ""))
                .bounds(leftPos + 40, topPos + 104, 140, 14).build();
            remove.active = v.tier() != PipeTier.NONE;
            addRenderableWidget(remove);
        } else {
            boolean items = section == Section.ITEMS;
            boolean whitelist = items ? v.itemWhitelist() : v.fluidWhitelist();
            Button mode = Button.builder(Component.literal(
                    whitelist ? "Whitelist (only these)" : "Blacklist (all but these)"),
                    btn -> send(items
                        ? PipeActionPayload.Action.TOGGLE_ITEM_MODE
                        : PipeActionPayload.Action.TOGGLE_FLUID_MODE, 0, ""))
                .bounds(leftPos + 40, topPos + 59, 140, 14).build();
            addRenderableWidget(mode);
        }
    }

    private static String capitalise(String s) {
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (section != Section.SETTINGS && (button == 0 || button == 1)) {
            int col = (int) (mx - (leftPos + CELL_X)) / 18;
            int row = (int) (my - (topPos + CELL_Y)) / 18;
            if (mx >= leftPos + CELL_X && my >= topPos + CELL_Y
                    && col >= 0 && col < 3 && row >= 0 && row < 3) {
                ItemStack carried = menu.getCarried();
                String value = "";
                if (button == 0 && !carried.isEmpty())
                    value = section == Section.ITEMS
                        ? PipeExtractorBlockEntity.itemId(carried)
                        : PipeExtractorBlockEntity.carriedFluidId(carried);
                if (button == 1 || value.isEmpty() && carried.isEmpty()
                        || !value.isEmpty())
                    send(section == Section.ITEMS
                        ? PipeActionPayload.Action.SET_ITEM_FILTER
                        : PipeActionPayload.Action.SET_FLUID_FILTER,
                        row * 3 + col, value);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override protected void renderBg(GuiGraphics g, float partial,
            int mx, int my) {
        GuiTheme.window(g, leftPos, topPos, imageWidth, imageHeight);
        GuiTheme.card(g, leftPos + 6, topPos + 56, 208, 84);
        var v = view();
        if (v != null && section == Section.SETTINGS) {
            GuiTheme.text(g, font, "Side: " + capitalise(side.getName())
                + "   Upgrade: " + capitalise(
                    v.tier().name().toLowerCase(Locale.ROOT)),
                leftPos + 11, topPos + 59, 198, GuiTheme.TEXT);
            String holding = holdingText(v);
            if (!holding.isEmpty())
                GuiTheme.centred(g, font, holding, leftPos + 110,
                    topPos + 123, GuiTheme.ORANGE);
            if (!v.tier().redstoneControl())
                GuiTheme.centred(g, font,
                    "Redstone needs Basic+, distribution Improved+",
                    leftPos + 110, topPos + 133, GuiTheme.MUTED);
        } else if (v != null) {
            List<String> entries = section == Section.ITEMS
                ? v.itemFilter() : v.fluidFilter();
            for (int i = 0; i < PipeExtractorBlockEntity.FILTER_SLOTS; i++) {
                int x = leftPos + CELL_X + (i % 3) * 18;
                int y = topPos + CELL_Y + (i / 3) * 18;
                GuiTheme.slot(g, x, y);
                ItemStack ghost = ghostStack(entries.get(i));
                if (!ghost.isEmpty()) g.renderItem(ghost, x, y);
                else if (!entries.get(i).isEmpty())
                    GuiTheme.centred(g, font, "?", x + 8, y + 4, GuiTheme.CYAN);
            }
            GuiTheme.centred(g, font, section == Section.ITEMS
                    ? "Click a cell with an item on the cursor"
                    : "Click a cell with a filled container on the cursor",
                leftPos + 110, topPos + 133, GuiTheme.MUTED);
        }
        GuiTheme.playerSlots(g, leftPos + PipeMenu.PLAYER_X,
            topPos + PipeMenu.PLAYER_Y);
    }

    private String holdingText(PipeExtractorBlockEntity.SideView v) {
        if (v.pendingItemCount() > 0)
            return "Holding " + v.pendingItemCount() + "x "
                + pretty(v.pendingItem()) + " (destination refused it)";
        if (v.pendingFluidAmount() > 0)
            return "Holding " + v.pendingFluidAmount() + " mB "
                + pretty(v.pendingFluid()) + " (destination refused it)";
        if (v.pendingEnergy() > 0)
            return "Holding " + v.pendingEnergy()
                + " FE (destination refused it)";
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
        if (section == Section.ITEMS) {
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
        if (v != null && section != Section.SETTINGS) {
            int col = (mx - (leftPos + CELL_X)) / 18;
            int row = (my - (topPos + CELL_Y)) / 18;
            if (mx >= leftPos + CELL_X && my >= topPos + CELL_Y
                    && col >= 0 && col < 3 && row >= 0 && row < 3) {
                String id = (section == Section.ITEMS
                    ? v.itemFilter() : v.fluidFilter()).get(row * 3 + col);
                if (!id.isEmpty())
                    g.renderTooltip(font, Component.literal(
                        pretty(id) + " (" + id + ")"), mx, my);
            }
        }
    }
}
