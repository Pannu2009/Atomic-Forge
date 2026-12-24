package com.arzh.atomicforge.client;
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
/** All Phase 7 machines: 220x214, info column left, slots right,
 *  player inventory centred below. No text/slot overlap. */
public class SimpleMachineScreen
        extends AbstractContainerScreen<SimpleMachineMenu> {
    public SimpleMachineScreen(SimpleMachineMenu menu, Inventory inv,
            Component title) {
        super(menu, inv, title);
        imageWidth = 220;
        imageHeight = 214;
    }
    @Override protected void renderBg(GuiGraphics g, float partial,
            int mx, int my) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFFC6C6C6);
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + 2, 0xFFFFFFFF);
        g.fill(leftPos, topPos, leftPos + 2, topPos + imageHeight, 0xFFFFFFFF);
        g.fill(leftPos, topPos + imageHeight - 2, leftPos + imageWidth, topPos + imageHeight, 0xFF555555);
        g.fill(leftPos + imageWidth - 2, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF555555);
        g.fill(leftPos + 8, topPos + 18, leftPos + 158, topPos + 124, 0xFFB8B8B8);
        var d = menu.data;
        MachineKind kind = menu.kind;
        SimpleMachineBlockEntity be = menu.machine();
        int x = leftPos + 12, y = topPos + 22;
        Phase7Logic.Status status = Phase7Logic.Status.byCode(d.get(11));
        int dot = switch (status) {
            case RUNNING -> 0xFF2E9E8B;
            case IDLE -> 0xFF64748B;
            case HEATING -> 0xFFD97706;
            default -> 0xFFDC2626;
        };
        g.fill(x, y + 1, x + 6, y + 7, dot);
        line(g, status.label, x + 10, y);
        y += 14;
        if (kind.hasEnergy()) {
            int energy = GuiEncoding.decodeEnergy(d.get(0), d.get(2));
            int cap = GuiEncoding.decodeEnergy(d.get(1), 0);
            line(g, "Energy  " + GuiEncoding.energyText(energy, cap), x, y);
            y += 11;
            bar(g, x, y, 140, cap == 0 ? 0 : (double) energy / cap, 0xFF1B8FBF);
            y += 10;
        }
        y = tankLine(g, x, y, inLabel(kind),
            be != null ? be.tankIn : null, d.get(3), d.get(4));
        y = tankLine(g, x, y, auxLabel(kind),
            be != null ? be.tankAux : null, d.get(5), d.get(6));
        y = tankLine(g, x, y, outLabel(kind),
            be != null ? be.tankOut : null, d.get(7), d.get(8));
        line(g, "Temp  " + (d.get(10) / 10) + " C", x, y);
        y += 12;
        if (d.get(12) > 0) {
            line(g, "Rate  " + d.get(12) + rateUnit(kind), x, y);
            y += 12;
        }
        line(g, "Progress  " + d.get(9) + "%", x, topPos + 106);
        bar(g, x, topPos + 117, 140, d.get(9) / 100.0, 0xFF2E9E8B);
        if (kind.hasInputSlot) {
            line(g, inputLabel(kind), leftPos + SimpleMachineMenu.INPUT_X - 2,
                topPos + SimpleMachineMenu.INPUT_Y - 12);
            slotFrame(g, SimpleMachineMenu.INPUT_X, SimpleMachineMenu.INPUT_Y);
        }
        if (kind.hasOutputSlot) {
            line(g, "Output", leftPos + SimpleMachineMenu.OUTPUT_X - 2,
                topPos + SimpleMachineMenu.OUTPUT_Y - 12);
            slotFrame(g, SimpleMachineMenu.OUTPUT_X, SimpleMachineMenu.OUTPUT_Y);
        }
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                slotFrame(g, SimpleMachineMenu.PLAYER_X + col * 18,
                    SimpleMachineMenu.PLAYER_Y + row * 18);
        for (int col = 0; col < 9; col++)
            slotFrame(g, SimpleMachineMenu.PLAYER_X + col * 18,
                SimpleMachineMenu.PLAYER_Y + 58);
    }
    private void bar(GuiGraphics g, int x, int y, int w, double frac, int colour) {
        g.fill(x, y, x + w, y + 6, 0xFF8B8B8B);
        int filled = (int) (w * Math.max(0, Math.min(1, frac)));
        if (filled > 0) g.fill(x, y, x + filled, y + 6, colour);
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
        String shortFluid = fluid.replace(" Water", "")
            .replace("minecraft:", "");
        line(g, label + "  " + shortFluid + "  " + GuiEncoding.fluidText(
            GuiEncoding.decodeFluid(amountDiv10),
            GuiEncoding.decodeFluid(capDiv10)), x, y);
        return y + 12;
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
        g.fill(px, py, px + 18, py + 18, 0xFF8B8B8B);
        g.fill(px, py, px + 18, py + 1, 0xFF373737);
        g.fill(px, py, px + 1, py + 18, 0xFF373737);
        g.fill(px, py + 17, px + 18, py + 18, 0xFFFFFFFF);
        g.fill(px + 17, py, px + 18, py + 18, 0xFFFFFFFF);
    }
    private void line(GuiGraphics g, String text, int x, int y) {
        g.drawString(font, font.plainSubstrByWidth(text, 142), x, y, 0xFF404040);
    }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 12, 8, 0xFF404040);
        g.drawString(font, playerInventoryTitle, SimpleMachineMenu.PLAYER_X,
            SimpleMachineMenu.PLAYER_Y - 11, 0xFF404040);
    }
    @Override public void render(GuiGraphics g, int mx, int my,
            float partial) {
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
    }
}
