package com.arzh.atomicforge.client;
import com.arzh.atomiccore.api.MachineStatus;
import com.arzh.atomiccore.client.GuiHelpers;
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
 * Controller screen: info column, input/output slots, player inventory.
 * Fluid in/out are separate compact lines (no overflow), and the progress
 * bar is a full 8px tall inside the panel.
 */
public class AcceleratorScreen extends AbstractContainerScreen<AcceleratorMenu> {
    private Button plusButton;
    private boolean listOpen;
    private static final int LIST_W = 150, ROW_H = 14;
    public AcceleratorScreen(AcceleratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 248; imageHeight = 266;
    }
    @Override protected void init() {
        super.init();
        // Small "+" beside the input slots; shown only when the current
        // input has multiple valid recipes. Opens the selection list.
        // Server re-validates the choice from the packet.
        plusButton = Button.builder(Component.literal("+"),
                b -> listOpen = !listOpen)
            .bounds(leftPos + AcceleratorMenu.INPUT_X + 38,
                topPos + AcceleratorMenu.INPUT_Y, 12, 12).build();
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
    private int listX() { return leftPos + 86; }
    private int listY() { return topPos + 62; }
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
        panel(g);
        var d = menu.data;
        int x = leftPos + 12, y = topPos + 22;
        int hgt = switch (d.get(6)) { case 7 -> 5; case 11 -> 7; case 16 -> 9; default -> 0; };
        String size = d.get(6) == 0 ? "-" : d.get(6) + "x" + d.get(6) + "x" + hgt;
        String tier = switch (d.get(6)) {
            case 7 -> "Experimental"; case 11 -> "Industrial";
            case 16 -> "Advanced"; default -> "";
        };
        line(g, size + " " + tier, x, y);
        line(g, (d.get(4) == 1 ? "Formed" : "Unformed") + "  " + d.get(15) + "%", x, y + 12);
        ProcessingLogic.Detail detail = ProcessingLogic.Detail.byCode(d.get(20));
        int dot = switch (detail) {
            case PROCESSING -> 0xFF2E9E8B;
            case READY, PRESSURIZING -> 0xFF1B8FBF;
            case PAUSED_ENERGY, PAUSED_OUTPUT -> 0xFFD97706;
            case INVALID, RING_TOO_SMALL, PAUSED_OVERHEAT, PAUSED_SCALDING -> 0xFFDC2626;
            case IDLE -> 0xFF64748B;
        };
        g.fill(x, y + 26, x + 6, y + 32, dot);
        line(g, detail.label, x + 10, y + 24);
        int energy = GuiEncoding.decodeEnergy(d.get(0), d.get(19));
        int cap = GuiEncoding.decodeEnergy(d.get(1), 0);
        line(g, "Energy  " + GuiEncoding.energyText(energy, cap), x, y + 38);
        bar(g, x, y + 49, 158, cap == 0 ? 0 : (double) energy / cap, 0xFF1B8FBF);
        int temp = d.get(3) * 1000 + d.get(31);
        line(g, String.format(java.util.Locale.ROOT,
            "Pressure  %.1f bar", d.get(2) / 10.0), x, y + 58);
        line(g, "Temp  " + GuiEncoding.compact(temp) + " C"
            + (temp > 100 ? "  (slow)" : ""), x, y + 70);
        line(g, "Fluid in   " + GuiEncoding.fluidText(
            GuiEncoding.decodeFluid(d.get(12)),
            GuiEncoding.decodeFluid(d.get(13))), x, y + 82);
        line(g, "Fluid out  " + GuiEncoding.fluidText(
            GuiEncoding.decodeFluid(d.get(14)),
            GuiEncoding.decodeFluid(d.get(18))), x, y + 94);
        line(g, "Coolant    " + GuiEncoding.fluidText(
            GuiEncoding.decodeFluid(d.get(24)),
            GuiEncoding.decodeFluid(d.get(25)))
            + "  " + d.get(27) + "/s", x, y + 106);
        line(g, "Ports  E" + d.get(7) + "  Item " + d.get(8) + "/" + d.get(9)
            + "  Fluid " + d.get(10) + "/" + d.get(11), x, y + 118);
        String selected = menu.controller() == null ? ""
            : menu.controller().selectedRecipeId();
        String active = menu.controller() == null ? ""
            : menu.controller().activeRecipeId();
        var selHolder = RecipeCatalog.byId(
            Minecraft.getInstance().level, selected);
        String req = selHolder == null ? ""
            : "  " + (int) selHolder.value().requiredPressure() + " bar";
        line(g, "Recipe  " + pretty(selected) + req, x, y + 130);
        if (plusButton != null) {
            boolean multi = candidates().size() > 1;
            plusButton.visible = multi;
            if (!multi) listOpen = false;
        }
        int up = d.get(29);
        line(g, "Upgrades  S" + up / 100 + " E" + (up / 10 % 10)
            + " C" + (up % 10) + (d.get(30) == 1 ? "   Redstone pause" : ""),
            x, y + 142);
        line(g, (active.isEmpty() ? "Progress  " : "Running  ")
            + d.get(16) + "%", x, y + 154);
        bar(g, x, y + 165, 158, d.get(16) / 100.0, 0xFF2E9E8B);
        line(g, "Input", leftPos + AcceleratorMenu.INPUT_X,
            topPos + AcceleratorMenu.INPUT_Y - 12);
        line(g, "Output", leftPos + AcceleratorMenu.OUTPUT_X,
            topPos + AcceleratorMenu.OUTPUT_Y - 12);
        slotFrames(g, AcceleratorMenu.INPUT_X, AcceleratorMenu.INPUT_Y);
        slotFrames(g, AcceleratorMenu.OUTPUT_X, AcceleratorMenu.OUTPUT_Y);
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                slotFrame(g, AcceleratorMenu.PLAYER_X + col * 18,
                    AcceleratorMenu.PLAYER_Y + row * 18);
        for (int col = 0; col < 9; col++)
            slotFrame(g, AcceleratorMenu.PLAYER_X + col * 18,
                AcceleratorMenu.PLAYER_Y + 58);
    }
    private void panel(GuiGraphics g) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFFC6C6C6);
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + 2, 0xFFFFFFFF);
        g.fill(leftPos, topPos, leftPos + 2, topPos + imageHeight, 0xFFFFFFFF);
        g.fill(leftPos, topPos + imageHeight - 2, leftPos + imageWidth, topPos + imageHeight, 0xFF555555);
        g.fill(leftPos + imageWidth - 2, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF555555);
        g.fill(leftPos + 8, topPos + 18, leftPos + 178, topPos + 196, 0xFFB8B8B8);
    }
    private void bar(GuiGraphics g, int x, int y, int w, double frac, int colour) {
        g.fill(x, y, x + w, y + 6, 0xFF8B8B8B);
        int filled = (int) (w * Math.max(0, Math.min(1, frac)));
        if (filled > 0) g.fill(x, y, x + filled, y + 6, colour);
    }
    private void slotFrames(GuiGraphics g, int sx, int sy) {
        slotFrame(g, sx, sy);
        slotFrame(g, sx + 18, sy);
    }
    private void slotFrame(GuiGraphics g, int sx, int sy) {
        int px = leftPos + sx - 1, py = topPos + sy - 1;
        g.fill(px, py, px + 18, py + 18, 0xFF8B8B8B);
        g.fill(px, py, px + 18, py + 1, 0xFF373737);
        g.fill(px, py, px + 1, py + 18, 0xFF373737);
        g.fill(px, py + 17, px + 18, py + 18, 0xFFFFFFFF);
        g.fill(px + 17, py, px + 18, py + 18, 0xFFFFFFFF);
    }
    private void line(GuiGraphics g, String text, int x, int y) {
        g.drawString(font, font.plainSubstrByWidth(text, 162), x, y, 0xFF404040);
    }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 12, 8, 0xFF404040);
        g.drawString(font, playerInventoryTitle, AcceleratorMenu.PLAYER_X, AcceleratorMenu.PLAYER_Y - 11, 0xFF404040);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        if (listOpen) {
            List<RecipeHolder<TransmutationRecipe>> list = candidates();
            String selected = menu.controller() == null ? ""
                : menu.controller().selectedRecipeId();
            int lx = listX(), ly = listY(), lh = 14 + list.size() * ROW_H + 2;
            g.fill(lx - 1, ly - 1, lx + LIST_W + 1, ly + lh, 0xFF555555);
            g.fill(lx, ly, lx + LIST_W, ly + lh - 1, 0xFFC6C6C6);
            line(g, "Select recipe", lx + 4, ly + 3);
            for (int i = 0; i < list.size(); i++) {
                var h = list.get(i);
                int ry = ly + 14 + i * ROW_H;
                boolean hover = mx >= lx && mx < lx + LIST_W
                    && my >= ry && my < ry + ROW_H;
                if (hover) g.fill(lx, ry, lx + LIST_W, ry + ROW_H, 0xFFA8D8EA);
                String mark = h.id().toString().equals(selected) ? "> " : "  ";
                String row=mark + pretty(h.id().toString()) + " " + h.value().minRing() + "x" + h.value().minRing() + "+ " + h.value().energyPerTick() + " FE/t " + (int) h.value().requiredPressure() + " bar";
                g.drawString(font,font.plainSubstrByWidth(row,LIST_W-8),lx+4,ry+3,0xFF404040);
            }
        }
        renderTooltip(g, mx, my);
    }
}
