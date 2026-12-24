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
/** All Phase 7 machines: 220x228, title bar with status, info card left,
 *  slots right, player inventory centred below. */
public class SimpleMachineScreen
        extends AbstractContainerScreen<SimpleMachineMenu> {
    public SimpleMachineScreen(SimpleMachineMenu menu, Inventory inv,
            Component title) {
        super(menu, inv, title);
        imageWidth = 220;
        imageHeight = 228;
    }
    @Override protected void renderBg(GuiGraphics g, float partial,
            int mx, int my) {
        var d = menu.data;
        MachineKind kind = menu.kind;
        SimpleMachineBlockEntity be = menu.machine();
        int x = leftPos + 11, right = leftPos + 157;
        GuiTheme.window(g, leftPos, topPos, imageWidth, imageHeight);
        GuiTheme.card(g, leftPos + 6, topPos + 19, 156, 112);
        GuiTheme.card(g, leftPos + 166, topPos + 19, 48, 112);

        Phase7Logic.Status status = Phase7Logic.Status.byCode(d.get(11));
        int dot = switch (status) {
            case RUNNING -> GuiTheme.TEAL;
            case IDLE -> GuiTheme.IDLE;
            case HEATING -> GuiTheme.ORANGE;
            default -> GuiTheme.RED;
        };
        GuiTheme.status(g, font, status.label, leftPos + imageWidth - 7, topPos + 5,
            imageWidth - font.width(title) - 24, dot);

        int y = topPos + 23;
        if (kind.hasEnergy()) {
            int energy = GuiEncoding.decodeEnergy(d.get(0), d.get(2));
            int cap = GuiEncoding.decodeEnergy(d.get(1), 0);
            GuiTheme.text(g, font, "Energy", x, y, 60, GuiTheme.MUTED);
            GuiTheme.right(g, font, GuiEncoding.energyText(energy, cap), right, y, GuiTheme.TEXT);
            GuiTheme.bar(g, x, y + 10, 146, 4, cap == 0 ? 0 : (double) energy / cap, GuiTheme.CYAN);
            y += 18;
        }
        y = tank(g, x, y, inLabel(kind),
            be != null ? be.tankIn : null, d.get(3), d.get(4), GuiTheme.BLUE);
        y = tank(g, x, y, auxLabel(kind),
            be != null ? be.tankAux : null, d.get(5), d.get(6), GuiTheme.CYAN);
        y = tank(g, x, y, outLabel(kind),
            be != null ? be.tankOut : null, d.get(7), d.get(8), GuiTheme.TEAL);
        GuiTheme.text(g, font, (d.get(10) / 10) + " C", x, y, 50, GuiTheme.TEXT);
        if (d.get(12) > 0)
            GuiTheme.right(g, font, d.get(12) + rateUnit(kind), right, y, GuiTheme.TEXT);

        GuiTheme.bar(g, x, topPos + 117, 146, 11, d.get(9) / 100.0, 0xFF0F766E);
        GuiTheme.centred(g, font, "Progress " + d.get(9) + "%", x + 73, topPos + 119, GuiTheme.TEXT);

        if (kind.hasInputSlot) {
            GuiTheme.centred(g, font, inputLabel(kind), leftPos + SimpleMachineMenu.INPUT_X + 8,
                topPos + SimpleMachineMenu.INPUT_Y - 12, GuiTheme.MUTED);
            GuiTheme.slot(g, leftPos + SimpleMachineMenu.INPUT_X, topPos + SimpleMachineMenu.INPUT_Y);
        }
        if (kind.hasOutputSlot) {
            GuiTheme.centred(g, font, "Output", leftPos + SimpleMachineMenu.OUTPUT_X + 8,
                topPos + SimpleMachineMenu.OUTPUT_Y - 12, GuiTheme.MUTED);
            GuiTheme.slot(g, leftPos + SimpleMachineMenu.OUTPUT_X, topPos + SimpleMachineMenu.OUTPUT_Y);
        }
        GuiTheme.playerSlots(g, leftPos + SimpleMachineMenu.PLAYER_X, topPos + SimpleMachineMenu.PLAYER_Y);
    }
    /** Two rows: label, fluid and amount, then a gauge. */
    private int tank(GuiGraphics g, int x, int y, String label,
            FluidTank tank, int amountDiv10, int capDiv10, int colour) {
        if (label == null) return y;
        String fluid = "empty";
        if (tank != null && !tank.isEmpty()) {
            FluidStack stack = tank.getFluid();
            fluid = stack.getFluid().getFluidType()
                .getDescription(stack).getString();
        }
        String shortFluid = fluid.replace(" Water", "")
            .replace("minecraft:", "");
        int a = GuiEncoding.decodeFluid(amountDiv10), c = GuiEncoding.decodeFluid(capDiv10);
        String amount = GuiEncoding.fluidText(a, c);
        GuiTheme.text(g, font, label + " " + shortFluid, x, y,
            142 - font.width(amount), GuiTheme.MUTED);
        GuiTheme.right(g, font, amount, leftPos + 157, y, GuiTheme.TEXT);
        GuiTheme.bar(g, x, y + 10, 146, 3, c == 0 ? 0 : (double) a / c, colour);
        return y + 16;
    }
    private String inLabel(MachineKind k) {
        return switch (k) {
            case CHILLER, WATER_PUMP, BOILER -> "In";
            case COOLING_TANK -> "Cold in";
            case LAVA_HEAT_GENERATOR -> "Lava";
            case ICE_CRUSHER -> null;
        };
    }
    private String auxLabel(MachineKind k) {
        return k == MachineKind.LAVA_HEAT_GENERATOR ? "Water in" : null;
    }
    private String outLabel(MachineKind k) {
        return switch (k) {
            case CHILLER, COOLING_TANK, BOILER,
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
            case CHILLER, ICE_CRUSHER, LAVA_HEAT_GENERATOR -> " FE/t";
            default -> " mB/t";
        };
    }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 5, GuiTheme.TEXT, false);
        g.drawString(font, playerInventoryTitle, SimpleMachineMenu.PLAYER_X,
            SimpleMachineMenu.PLAYER_Y - 11, GuiTheme.MUTED, false);
    }
    @Override public void render(GuiGraphics g, int mx, int my,
            float partial) {
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
    }
}
