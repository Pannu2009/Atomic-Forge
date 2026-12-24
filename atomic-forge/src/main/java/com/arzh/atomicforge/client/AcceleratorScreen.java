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
        imageWidth = 248; imageHeight = 248;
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
        g.fill(leftPos,topPos,leftPos+imageWidth,topPos+imageHeight,0xFFC6C6C6);
        g.fill(leftPos,topPos,leftPos+imageWidth,topPos+2,0xFFFFFFFF);
        g.fill(leftPos,topPos,leftPos+2,topPos+imageHeight,0xFFFFFFFF);
        g.fill(leftPos,topPos+imageHeight-2,leftPos+imageWidth,topPos+imageHeight,0xFF555555);
        g.fill(leftPos+imageWidth-2,topPos,leftPos+imageWidth,topPos+imageHeight,0xFF555555);
        var d = menu.data;
        int x = leftPos + 12, y = topPos + 20;
        int hgt = switch (d.get(6)) { case 7 -> 5; case 11 -> 7; case 16 -> 9; default -> 0; };
        String size = d.get(6) == 0 ? "—" : d.get(6) + "x" + d.get(6) + "x" + hgt;
        String tier = switch (d.get(6)) {
            case 7 -> "Experimental"; case 11 -> "Industrial";
            case 16 -> "Advanced"; default -> "";
        };
        line(g, "Accelerator: " + size + " " + tier, x, y);
        line(g, (d.get(4) == 1 ? "Structure: FORMED" : "Structure: unformed")
            + " (" + d.get(15) + "%)", x, y + 11);
        ProcessingLogic.Detail detail = ProcessingLogic.Detail.byCode(d.get(20));
        int dot = switch (detail) {
            case PROCESSING -> 0xFF3FD2C0;
            case READY -> 0xFF22D3EE;
            case PAUSED_ENERGY, PAUSED_OUTPUT -> 0xFFF59E0B;
            case INVALID, RING_TOO_SMALL, PAUSED_OVERHEAT, PAUSED_SCALDING -> 0xFFEF4444;
            case IDLE -> 0xFF94A3B8;
        };
        g.fill(x, y + 24, x + 6, y + 30, dot);
        line(g, detail.label, x + 10, y + 22);
        int energy = GuiEncoding.decodeEnergy(d.get(0), d.get(19));
        int cap = GuiEncoding.decodeEnergy(d.get(1), 0);
        GuiHelpers.gauge(g, x, y + 34, 10, 44,
            cap == 0 ? 0 : (double) energy / cap, 0xFF22D3EE);
        line(g, "Energy:", x + 16, y + 34);
        line(g, GuiEncoding.energyText(energy, cap), x + 16, y + 45);
        line(g, "Pressure: " + GuiHelpers.pressureText(d.get(2) / 10.0).getString(),
            x + 16, y + 56);
        line(g, "Temp: " + GuiHelpers.temperatureText(d.get(3) / 10.0).getString(),
            x + 16, y + 67);
        line(g, "Fluid in: " + GuiEncoding.fluidText(
            GuiEncoding.decodeFluid(d.get(12)),
            GuiEncoding.decodeFluid(d.get(13))), x, y + 82);
        line(g, "Fluid out: " + GuiEncoding.fluidText(
            GuiEncoding.decodeFluid(d.get(14)),
            GuiEncoding.decodeFluid(d.get(18))), x, y + 93);
        line(g, "Coolant: " + GuiEncoding.fluidText(GuiEncoding.decodeFluid(d.get(24)), GuiEncoding.decodeFluid(d.get(25)))
            + " " + d.get(27) + " mB/s" + (d.get(28)==1?" OVERHEATED":""), x, y + 104);
        line(g, "Ports  energy:" + d.get(7) + " item-in:" + d.get(8)
            + " item-out:" + d.get(9), x, y + 106);
        line(g, "         fluid-in:" + d.get(10) + " fluid-out:" + d.get(11),
            x, y + 117);
        String selected = menu.controller() == null ? ""
            : menu.controller().selectedRecipeId();
        String active = menu.controller() == null ? ""
            : menu.controller().activeRecipeId();
        line(g, "Recipe: " + pretty(selected)
            + (d.get(22) > 0 ? " (" + d.get(22) + "x" + d.get(22) + "+)" : "")
            + (d.get(21) > 0 ? " " + d.get(21) + " FE/t" : ""),
            x, topPos + 148);
        if (plusButton != null) {
            boolean multi = candidates().size() > 1;
            plusButton.visible = multi;
            if (!multi) listOpen = false;
        }
        line(g, (active.isEmpty() ? "" : "Running ") + d.get(16) + "%",
            leftPos + 182, y + 130);
        // Progress bar: 160 wide, 8 tall, fully inside the panel.
        int barY = y + 141;
        g.fill(x, barY, x + 160, barY + 8, 0xFF0D161A);
        g.fill(x + 1, barY + 1,
            x + 1 + 158 * Math.max(0, Math.min(100, d.get(16))) / 100,
            barY + 7, 0xFF22D3EE);
        // Machine slots (coordinates shared with AcceleratorMenu).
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
    private void slotFrames(GuiGraphics g, int sx, int sy) {
        slotFrame(g, sx, sy);
        slotFrame(g, sx + 18, sy);
    }
    private void slotFrame(GuiGraphics g, int sx, int sy) {
        int px = leftPos + sx - 1, py = topPos + sy - 1;
        g.fill(px, py, px + 18, py + 18, 0xFF8B8B8B);
        g.fill(px, py, px + 18, py + 1, 0xFF3FA7C4);
        g.fill(px, py, px + 1, py + 18, 0xFF3FA7C4);
    }
    private void line(GuiGraphics g, String text, int x, int y) {
        g.drawString(font, text, x, y, 0xFF404040);
    }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 12, 8, 0xFF404040);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        if (listOpen) {
            List<RecipeHolder<TransmutationRecipe>> list = candidates();
            String selected = menu.controller() == null ? ""
                : menu.controller().selectedRecipeId();
            int lx = listX(), ly = listY(), lh = 14 + list.size() * ROW_H + 2;
            g.fill(lx - 1, ly - 1, lx + LIST_W + 1, ly + lh, 0xFF3FA7C4);
            g.fill(lx, ly, lx + LIST_W, ly + lh - 1, 0xFF0D161A);
            line(g, "Select recipe", lx + 4, ly + 3);
            for (int i = 0; i < list.size(); i++) {
                var h = list.get(i);
                int ry = ly + 14 + i * ROW_H;
                boolean hover = mx >= lx && mx < lx + LIST_W
                    && my >= ry && my < ry + ROW_H;
                if (hover) g.fill(lx, ry, lx + LIST_W, ry + ROW_H, 0xFF164E63);
                String mark = h.id().toString().equals(selected) ? "> " : "  ";
                line(g, mark + pretty(h.id().toString())
                    + " " + h.value().minRing() + "x" + h.value().minRing()
                    + "+ " + h.value().energyPerTick() + " FE/t",
                    lx + 4, ry + 3);
            }
        }
        renderTooltip(g, mx, my);
    }
}
