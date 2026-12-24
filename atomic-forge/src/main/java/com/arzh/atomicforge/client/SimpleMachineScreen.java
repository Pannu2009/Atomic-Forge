package com.arzh.atomicforge.client;
import com.arzh.atomiccore.client.GuiHelpers;
import com.arzh.atomicforge.blockentity.SimpleMachineBlockEntity;
import com.arzh.atomicforge.machine.GuiEncoding;
import com.arzh.atomicforge.machine.MachineKind;
import com.arzh.atomicforge.machine.Phase7Logic;
import com.arzh.atomicforge.menu.SimpleMachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
/**
 * One screen for all Phase 7 machines, simple vanilla layout
 * (176x166, no GUI texture: Atomic Core panel + gauges + text,
 * same drawing style as AcceleratorScreen). Amounts come from
 * ContainerData; fluid names come from the client block entity
 * update tag. Tank lines are labelled by role per kind.
 */
public class SimpleMachineScreen
        extends AbstractContainerScreen<SimpleMachineMenu> {
    public SimpleMachineScreen(SimpleMachineMenu menu, Inventory inv,
            Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 166;
    }
    @Override protected void renderBg(GuiGraphics g, float partial,
            int mx, int my) {
        g.fill(leftPos,topPos,leftPos+imageWidth,topPos+imageHeight,0xFFC6C6C6);g.fill(leftPos,topPos,leftPos+imageWidth,topPos+2,0xFFFFFFFF);g.fill(leftPos,topPos,leftPos+2,topPos+imageHeight,0xFFFFFFFF);g.fill(leftPos,topPos+imageHeight-2,leftPos+imageWidth,topPos+imageHeight,0xFF555555);g.fill(leftPos+imageWidth-2,topPos,leftPos+imageWidth,topPos+imageHeight,0xFF555555);
        var d = menu.data;
        MachineKind kind = menu.kind;
        SimpleMachineBlockEntity be = menu.machine();
        int x = leftPos + 8, y = topPos + 18;
        Phase7Logic.Status status = Phase7Logic.Status.byCode(d.get(11));
        int dot = switch (status) {
            case RUNNING -> 0xFF3FD2C0;
            case IDLE -> 0xFF94A3B8;
            case HEATING -> 0xFFF59E0B;
            default -> 0xFFEF4444;
        };
        g.fill(x, y + 1, x + 6, y + 7, dot);
        line(g, status.label, x + 10, y);
        y += 12;
        if (kind.hasEnergy()) {
            int energy = GuiEncoding.decodeEnergy(d.get(0), d.get(2));
            int cap = GuiEncoding.decodeEnergy(d.get(1), 0);
            GuiHelpers.gauge(g, x, y, 8, 34,
                cap == 0 ? 0 : (double) energy / cap, 0xFF22D3EE);
            line(g, "Energy: " + GuiEncoding.energyText(energy, cap),
                x + 12, y);
            y += 11;
        }
        y = tankLine(g, x, y, inLabel(kind),
            be != null ? be.tankIn : null, d.get(3), d.get(4));
        y = tankLine(g, x, y, auxLabel(kind),
            be != null ? be.tankAux : null, d.get(5), d.get(6));
        y = tankLine(g, x, y, outLabel(kind),
            be != null ? be.tankOut : null, d.get(7), d.get(8));
        line(g, "Temp: " + GuiHelpers.temperatureText(d.get(10) / 10.0)
            .getString(), x + (kind.hasEnergy() ? 12 : 0), y);
        y += 11;
        if (d.get(12) > 0)
            line(g, "Rate: " + d.get(12) + rateUnit(kind), x, y);
        // Progress bar above the player inventory.
        int barY = topPos + 70;
        GuiHelpers.progressBar(g, x, barY, 160, 8, d.get(9) / 100.0,
            0xFF22D3EE);
        // Slots (coordinates shared with SimpleMachineMenu).
        if (kind.hasInputSlot) {
            line(g, inputLabel(kind),
                leftPos + SimpleMachineMenu.INPUT_X - 4,
                topPos + SimpleMachineMenu.INPUT_Y - 11);
            slotFrame(g, SimpleMachineMenu.INPUT_X,
                SimpleMachineMenu.INPUT_Y);
        }
        if (kind.hasOutputSlot) {
            line(g, "Output", leftPos + SimpleMachineMenu.OUTPUT_X - 4,
                topPos + SimpleMachineMenu.OUTPUT_Y - 11);
            slotFrame(g, SimpleMachineMenu.OUTPUT_X,
                SimpleMachineMenu.OUTPUT_Y);
        }
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                slotFrame(g, SimpleMachineMenu.PLAYER_X + col * 18,
                    SimpleMachineMenu.PLAYER_Y + row * 18);
        for (int col = 0; col < 9; col++)
            slotFrame(g, SimpleMachineMenu.PLAYER_X + col * 18,
                SimpleMachineMenu.PLAYER_Y + 58);
    }
    private int tankLine(GuiGraphics g, int x, int y, String label,
            FluidTank tank, int amountDiv10, int capDiv10) {
        if (label == null) return y;
        String fluid = "empty";
        if (tank != null && !tank.isEmpty()) {
            FluidStack stack = tank.getFluid();
            fluid = stack.getFluid().getFluidType()
                .getDescription(stack).getString();
        }
        line(g, label + ": " + fluid + " " + GuiEncoding.fluidText(GuiEncoding.decodeFluid(amountDiv10),GuiEncoding.decodeFluid(capDiv10)), x + 12, y);
        return y + 11;
    }
    private String inLabel(MachineKind k) {
        return switch (k) {
            case CHILLER, WATER_PUMP, BOILER, STEAM_TURBINE -> "In";
            case COOLING_TANK -> "Cold in";
            case STEAM_PIPE -> "Buffer";
            case LAVA_HEAT_GENERATOR -> "Lava";
            case ICE_CRUSHER -> null;
        };
    }
    private String auxLabel(MachineKind k) {
        return k == MachineKind.LAVA_HEAT_GENERATOR ? "Water in" : null;
    }
    private String outLabel(MachineKind k) {
        return switch (k) {
            case CHILLER, COOLING_TANK, BOILER, STEAM_TURBINE,
                 LAVA_HEAT_GENERATOR -> "Out";
            default -> null;
        };
    }
    private String inputLabel(MachineKind k) {
        return switch (k) {
            case BOILER -> "Fuel";
            case COOLING_TANK -> "Crushed";
            default -> "Input";
        };
    }
    private String rateUnit(MachineKind k) {
        return switch (k) {
            case CHILLER, ICE_CRUSHER, LAVA_HEAT_GENERATOR, STEAM_TURBINE -> " FE/t";
            default -> " mB/t";
        };
    }
    private void slotFrame(GuiGraphics g, int sx, int sy) {
        int px = leftPos + sx - 1, py = topPos + sy - 1;
        g.fill(px, py, px + 18, py + 18, 0xFF8B8B8B);g.fill(px, py, px + 18, py + 1, 0xFF373737);g.fill(px, py, px + 1, py + 18, 0xFF373737);g.fill(px, py+17, px+18, py+18, 0xFFFFFFFF);g.fill(px+17, py, px+18, py+18, 0xFFFFFFFF);
    }
    private void line(GuiGraphics g, String text, int x, int y) {
        g.drawString(font, font.plainSubstrByWidth(text,160), x, y, 0xFF404040);
    }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 6, 0xFF404040);
        g.drawString(font, playerInventoryTitle, 8,
            SimpleMachineMenu.PLAYER_Y - 11, 0xFF404040);
    }
    @Override public void render(GuiGraphics g, int mx, int my,
            float partial) {
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
    }
}
