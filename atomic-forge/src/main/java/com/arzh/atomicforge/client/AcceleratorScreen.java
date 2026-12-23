package com.arzh.atomicforge.client;
import com.arzh.atomiccore.api.MachineStatus;
import com.arzh.atomiccore.client.GuiHelpers;
import com.arzh.atomicforge.machine.GuiEncoding;
import com.arzh.atomicforge.menu.AcceleratorMenu;
import com.arzh.atomicforge.recipe.AcceleratorRecipe;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
/** Controller info screen: size, formed, energy, pressure, temp, ports, status. */
public class AcceleratorScreen extends AbstractContainerScreen<AcceleratorMenu> {
    public AcceleratorScreen(AcceleratorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 220; imageHeight = 170;
    }
    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        GuiHelpers.panel(g, leftPos, topPos, imageWidth, imageHeight);
        var d = menu.data;
        int x = leftPos + 12, y = topPos + 22;
        String size = d.get(6) == 0 ? "—" : d.get(6) + "x" + d.get(6);
        String tier = switch (d.get(6)) {
            case 7 -> "Experimental"; case 11 -> "Industrial";
            case 16 -> "Advanced"; default -> "";
        };
        line(g, "Accelerator: " + size + " " + tier, x, y);
        line(g, (d.get(4) == 1 ? "Structure: FORMED" : "Structure: unformed")
            + " (" + d.get(15) + "%)", x, y + 14);
        line(g, "Status: " + MachineStatus.values()[
            Math.min(d.get(5), MachineStatus.values().length - 1)], x, y + 28);
        int energy = GuiEncoding.decodeEnergy(d.get(0), d.get(19));
        int cap = GuiEncoding.decodeEnergy(d.get(1), 0);
        GuiHelpers.gauge(g, x, y + 46, 10, 40,
            cap == 0 ? 0 : (double) energy / cap, 0xFF22D3EE);
        line(g, GuiHelpers.energyText(energy, cap).getString(), x + 16, y + 46);
        line(g, "Pressure: " + GuiHelpers.pressureText(d.get(2) / 10.0).getString(),
            x + 16, y + 60);
        line(g, "Temperature: " + GuiHelpers.temperatureText(d.get(3) / 10.0).getString(),
            x + 16, y + 74);
        line(g, "Fluid in: " + GuiHelpers.fluidText(
                GuiEncoding.decodeFluid(d.get(12)),
                GuiEncoding.decodeFluid(d.get(13))).getString()
            + "  out: " + GuiHelpers.fluidText(
                GuiEncoding.decodeFluid(d.get(14)),
                GuiEncoding.decodeFluid(d.get(18))).getString(), x + 16, y + 88);
        String recipe = d.get(17) >= 1 && d.get(17) <= AcceleratorRecipe.ALL.size()
            ? AcceleratorRecipe.ALL.get(d.get(17) - 1).id() : "none";
        line(g, "Recipe: " + recipe + "  Progress: " + d.get(16) + "%", x, y + 132);
        g.fill(x, y + 146, x + 176, y + 152, 0xFF1E293B);
        g.fill(x, y + 146, x + 176 * Math.min(100, d.get(16)) / 100, y + 152, 0xFF22D3EE);
        line(g, "Ports  energy:" + d.get(7) + " item-in:" + d.get(8)
            + " item-out:" + d.get(9), x, y + 106);
        line(g, "         fluid-in:" + d.get(10) + " fluid-out:" + d.get(11),
            x, y + 118);
    }
    private void line(GuiGraphics g, String text, int x, int y) {
        g.drawString(font, text, x, y, 0xFFE8F4F8);
    }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 12, 8, 0xFF22D3EE);
    }
    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
    }
}
