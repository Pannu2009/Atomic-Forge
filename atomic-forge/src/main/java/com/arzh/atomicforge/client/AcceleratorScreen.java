package com.arzh.atomicforge.client;
import com.arzh.atomicforge.machine.GuiEncoding;
import com.arzh.atomicforge.machine.ProcessingLogic;
import com.arzh.atomicforge.menu.AcceleratorMenu;
import com.arzh.atomicforge.network.SelectRecipePayload;
import com.arzh.atomicforge.recipe.RecipeCatalog;
import com.arzh.atomicforge.recipe.TransmutationRecipe;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
/**
 * Controller screen, 248x238 so it fits the smallest scaled window (240):
 * title bar with status, info card left, slots right, inventory below.
 */
public class AcceleratorScreen extends AbstractContainerScreen<AcceleratorMenu> {
    private Button plusButton;
    private boolean listOpen;
    private static final int LIST_W = 232, ROW_H = 14;
    public AcceleratorScreen(AcceleratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 248; imageHeight = 238;
    }
    @Override protected void init() {
        super.init();
        // Small "+" beside the input slots; shown only when the current
        // input has multiple valid recipes. Opens the selection list.
        // Server re-validates the choice from the packet.
        plusButton = Button.builder(Component.literal("+"),
                b -> listOpen = !listOpen)
            .bounds(leftPos + AcceleratorMenu.INPUT_X - 1,
                topPos + AcceleratorMenu.INPUT_Y + 20, 36, 14).build();
        plusButton.visible = false;
        addRenderableWidget(plusButton);
    }
    private List<RecipeHolder<TransmutationRecipe>> candidates() {
        var level = Minecraft.getInstance().level;
        List<RecipeHolder<TransmutationRecipe>> out = new ArrayList<>();
        for (int s = 0; s < 2; s++) {
            ItemStack stack = menu.getSlot(s).getItem();
            for (var h : RecipeCatalog.forInput(level, stack))
                if (!out.contains(h)) out.add(h);
        }
        return out;
    }
    private int listX() { return leftPos + 8; }
    private int listY() { return topPos + 28; }
    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (listOpen && button == 0) {
            List<RecipeHolder<TransmutationRecipe>> list = candidates();
            for (int i = 0; i < list.size(); i++) {
                int ry = listY() + 14 + i * ROW_H;
                if (mx >= listX() && mx < listX() + LIST_W
                        && my >= ry && my < ry + ROW_H) {
                    PacketDistributor.sendToServer(
                        new SelectRecipePayload(menu.pos(), list.get(i).id()));
                    listOpen = false;
                    return true;
                }
            }
            listOpen = false;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
    private String pretty(String id) {
        if (id == null || id.isEmpty()) return "none";
        String path = id.substring(id.indexOf(':') + 1).replace('_', ' ');
        return path;
    }
    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        var d = menu.data;
        int x = leftPos + 11, right = leftPos + 177;
        GuiTheme.window(g, leftPos, topPos, imageWidth, imageHeight);
        GuiTheme.card(g, leftPos + 6, topPos + 19, 176, 122);
        GuiTheme.card(g, leftPos + 186, topPos + 19, 56, 122);

        ProcessingLogic.Detail detail = ProcessingLogic.Detail.byCode(d.get(20));
        int dot = switch (detail) {
            case PROCESSING -> GuiTheme.TEAL;
            case READY, PRESSURIZING -> GuiTheme.CYAN;
            case PAUSED_ENERGY, PAUSED_OUTPUT -> GuiTheme.ORANGE;
            case INVALID, RING_TOO_SMALL, NEED_COILS, PAUSED_OVERHEAT, PAUSED_SCALDING -> GuiTheme.RED;
            case VALIDATING -> GuiTheme.CYAN;
            case IDLE -> GuiTheme.IDLE;
        };
        GuiTheme.status(g, font, detail.label, leftPos + imageWidth - 7, topPos + 5,
            imageWidth - font.width(title) - 24, dot);

        int ring = d.get(6);
        int hgt = d.get(34);
        String size = ring == 0 ? "No structure"
            : ring + "x" + ring + "x" + hgt + "  " + d.get(35) + " coils";
        GuiTheme.text(g, font, size, x, topPos + 23, 104, GuiTheme.CYAN);
        // Speed multiplier, labelled. (Progress % already sits on the
        // progress bar below, so it is not repeated here.)
        if (ring != 0) GuiTheme.right(g, font,
            String.format(java.util.Locale.ROOT, "Speed %.2fx", d.get(36) / 100.0),
            right, topPos + 23, GuiTheme.CYAN);

        int energy = GuiEncoding.decodeEnergy(d.get(0), d.get(19));
        int cap = GuiEncoding.decodeEnergy(d.get(1), 0);
        GuiTheme.text(g, font, "Energy", x, topPos + 35, 60, GuiTheme.MUTED);
        GuiTheme.right(g, font, GuiEncoding.energyText(energy, cap), right, topPos + 35, GuiTheme.TEXT);
        GuiTheme.bar(g, x, topPos + 45, 166, 4, cap == 0 ? 0 : (double) energy / cap, GuiTheme.CYAN);

        int temp = d.get(3) * 1000 + d.get(31);
        GuiTheme.text(g, font, String.format(java.util.Locale.ROOT,
                "Pressure %.1f bar", d.get(2) / 10.0),
            x, topPos + 53, 100, GuiTheme.TEXT);
        GuiTheme.right(g, font, GuiEncoding.compact(temp) + " C" + (temp > 100 ? " (slow)" : ""),
            right, topPos + 53, temp > 100 ? GuiTheme.ORANGE : GuiTheme.TEXT);

        tank(g, "In", 64, d.get(12), d.get(13), GuiTheme.BLUE);
        tank(g, "Out", 73, d.get(14), d.get(18), GuiTheme.TEAL);
        tank(g, "Coolant", 82, d.get(24), d.get(25), GuiTheme.CYAN);
        tank(g, "Steam", 91, d.get(32), d.get(33), GuiTheme.ORANGE);
        String selected = menu.controller() == null ? ""
            : menu.controller().selectedRecipeId();
        String active = menu.controller() == null ? ""
            : menu.controller().activeRecipeId();
        var selHolder = RecipeCatalog.byId(Minecraft.getInstance().level, selected);
        String req = selHolder == null ? ""
            : "  needs " + (int) selHolder.value().requiredPressure() + " bar";
        GuiTheme.text(g, font, "Recipe: " + pretty(selected) + req, x, topPos + 99, 166, GuiTheme.TEXT);
        String stage = com.arzh.atomicforge.multiblock.FreeSizeLogic.Stage
            .byCode(d.get(37)).label;
        String stageLine = d.get(4) == 1 ? stage
            : stage + " " + d.get(38) + "%"
                + (d.get(39) > 0 ? "  need " + d.get(39) + " more coils" : "");
        GuiTheme.text(g, font, stageLine, x, topPos + 109, 166, GuiTheme.MUTED);
        // Compact numbers so the line fits the 166px card instead of
        // truncating. Steam total is not repeated here: the recipe
        // line above already states the pressure it needs.
        String preview = selHolder == null
            ? "Ports E" + d.get(7) + "  Item " + d.get(8) + "/" + d.get(9)
                + "  Fluid " + d.get(10) + "/" + d.get(11)
            : GuiEncoding.compact(d.get(21)) + " FE/t  " + (d.get(42) / 10.0)
                + "s  Coolant " + GuiEncoding.compact(d.get(43)) + " mB/s";
        GuiTheme.text(g, font, preview, x, topPos + 118, 166, GuiTheme.MUTED);

        GuiTheme.bar(g, x, topPos + 128, 166, 11, d.get(16) / 100.0, 0xFF0F766E);
        GuiTheme.centred(g, font, (active.isEmpty() ? "Progress " : "Running ") + d.get(16) + "%",
            x + 83, topPos + 130, GuiTheme.TEXT);

        if (plusButton != null) {
            boolean multi = candidates().size() > 1;
            plusButton.visible = multi;
            if (!multi) listOpen = false;
        }

        int slotCentre = leftPos + AcceleratorMenu.INPUT_X + 17;
        GuiTheme.centred(g, font, "Input", slotCentre,
            topPos + AcceleratorMenu.INPUT_Y - 12, GuiTheme.MUTED);
        GuiTheme.centred(g, font, "Output", slotCentre,
            topPos + AcceleratorMenu.OUTPUT_Y - 12, GuiTheme.MUTED);
        for (int i = 0; i < 2; i++) {
            GuiTheme.slot(g, leftPos + AcceleratorMenu.INPUT_X + i * 18, topPos + AcceleratorMenu.INPUT_Y);
            GuiTheme.slot(g, leftPos + AcceleratorMenu.OUTPUT_X + i * 18, topPos + AcceleratorMenu.OUTPUT_Y);
        }
        GuiTheme.playerSlots(g, leftPos + AcceleratorMenu.PLAYER_X, topPos + AcceleratorMenu.PLAYER_Y);
    }
    private void tank(GuiGraphics g, String label, int dy, int amount, int capacity,
            int colour) {
        int a = GuiEncoding.decodeFluid(amount), c = GuiEncoding.decodeFluid(capacity);
        // Label column is wide enough for the full "Coolant" (the old
        // 28px column forced the truncated "Cool"); the gauge shifts
        // right and narrows, the amount stays right-aligned.
        GuiTheme.text(g, font, label, leftPos + 11, topPos + dy, 42, GuiTheme.MUTED);
        GuiTheme.bar(g, leftPos + 55, topPos + dy + 1, 28, 6, c == 0 ? 0 : (double) a / c, colour);
        GuiTheme.right(g, font, GuiEncoding.fluidText(a, c), leftPos + 177, topPos + dy, GuiTheme.TEXT);
    }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 5, GuiTheme.TEXT, false);
        g.drawString(font, playerInventoryTitle, AcceleratorMenu.PLAYER_X,
            AcceleratorMenu.PLAYER_Y - 11, GuiTheme.MUTED, false);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        if (listOpen) {
            List<RecipeHolder<TransmutationRecipe>> list = candidates();
        String selected = menu.controller() == null ? ""
                : menu.controller().selectedRecipeId();
            int lx = listX(), ly = listY(), lh = 14 + list.size() * ROW_H + 2;
            // Lift the popup above item icons, which otherwise poke through it.
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            g.fill(lx - 1, ly - 1, lx + LIST_W + 1, ly + lh + 1, GuiTheme.CYAN);
            g.fill(lx, ly, lx + LIST_W, ly + lh, 0xFF111821);
            GuiTheme.text(g, font, "Select recipe", lx + 4, ly + 3, LIST_W - 8, GuiTheme.CYAN);
            for (int i = 0; i < list.size(); i++) {
                var h = list.get(i);
                int ry = ly + 14 + i * ROW_H;
                boolean hover = mx >= lx && mx < lx + LIST_W
                    && my >= ry && my < ry + ROW_H;
                if (hover) g.fill(lx, ry, lx + LIST_W, ry + ROW_H, 0xFF23506A);
                boolean picked = h.id().toString().equals(selected);
                String info = h.value().minWidth() + " wide, " + h.value().minCoils() + " coils, "
                    + GuiEncoding.compact(h.value().energyPerTick()) + " FE/t, "
                    + (int) h.value().requiredPressure() + " bar";
                GuiTheme.text(g, font, pretty(h.id().toString()), lx + 4, ry + 3,
                    LIST_W - 14 - font.width(info), picked ? GuiTheme.TEAL : GuiTheme.TEXT);
                GuiTheme.right(g, font, info, lx + LIST_W - 4, ry + 3, GuiTheme.MUTED);
            }
            g.pose().popPose();
        } else {
            renderTooltip(g, mx, my);
        }
    }
}
