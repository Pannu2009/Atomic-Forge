package com.arzh.atomicforge.client;

import com.arzh.atomicforge.MachineKind;
import com.arzh.atomicforge.MachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    public MachineScreen(MachineMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = 166;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF1B2430);
        graphics.fill(x, y, x + imageWidth, y + 18, 0xFF0E3A3F);
        graphics.fill(x, y + 18, x + imageWidth, y + 19, 0xFF2EE6C8);

        int steamCap = menu.machine != null ? Math.max(1, menu.machine.kind.steamCap) : 1;
        int steamW = Math.min(120, menu.steam() * 120 / steamCap);
        graphics.fill(x + 28, y + 58, x + 148, y + 64, 0xFF0A0F14);
        graphics.fill(x + 28, y + 58, x + 28 + steamW, y + 64, 0xFF35C4E8);

        int progW = Math.min(120, menu.progress() * 120 / menu.maxProgress());
        graphics.fill(x + 28, y + 68, x + 148, y + 72, 0xFF0A0F14);
        graphics.fill(x + 28, y + 68, x + 28 + progW, y + 72, 0xFF2EE6C8);

        MachineKind kind = menu.machine != null ? menu.machine.kind : null;
        int fluidAmount = 0;
        int fluidCap = 10000;
        int fluidColor = 0xFF7FD4FF;
        if (kind == MachineKind.CONTROLLER || kind == MachineKind.CHILLER) {
            fluidAmount = menu.coolant();
            fluidColor = menu.coolantCode() == 2 ? 0xFFBFEFFF : 0xFF7FD4FF;
        } else if (kind == MachineKind.COOLING_TANK) {
            fluidAmount = menu.storage();
            fluidCap = menu.storageCap();
        } else if (kind == MachineKind.FLUID_OUTPUT_PORT) {
            fluidAmount = menu.scalding();
            fluidColor = 0xFFFF9A3C;
        } else if (kind == MachineKind.BOILER) {
            fluidAmount = menu.water();
            fluidColor = 0xFF3C7BD4;
        }
        int fluidW = Math.min(120, fluidAmount * 120 / Math.max(1, fluidCap));
        graphics.fill(x + 28, y + 74, x + 148, y + 78, 0xFF0A0F14);
        graphics.fill(x + 28, y + 74, x + 28 + fluidW, y + 78, fluidColor);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 5, 0xFFE8FFF9, false);
        MachineKind kind = menu.machine != null ? menu.machine.kind : null;
        String line = switch (kind == null ? MachineKind.BOILER : kind) {
            case BOILER -> "Steam " + menu.steam() + "  Water 20C " + menu.water() + "mb";
            case CONTROLLER -> menu.ringSize() >= 7
                    ? "Ring " + menu.ringSize() + "x" + menu.ringSize() + " coolant " + menu.coolant()
                            + "mb scalding " + menu.scalding() + "mb"
                    : "No ring: build 7x7 coils around me";
            case CHILLER -> "Water " + menu.water() + "mb coolant " + menu.coolant()
                    + "mb charge " + menu.charge();
            case CRUSHER -> "Ice -> 24 crushed ice (2s)";
            case COOLING_TANK -> "Tank " + menu.storage() + "/" + menu.storageCap() + "mb";
            case FLUID_OUTPUT_PORT -> "Scalding 85C " + menu.scalding() + "mb";
            case WASTE_BIN -> "Radioactive waste storage";
            case INPUT_PORT -> "Pushes items into machines";
            case OUTPUT_PORT -> "Pulls finished items out";
            case PIPE -> "Steam pipe";
        };
        graphics.drawString(font, line, 8, 22, 0xFFBFEFE4, false);
        if (kind == MachineKind.CONTROLLER) {
            graphics.drawString(font, menu.ringSize() >= 11
                    ? "11x11+ needs ice water -15C" : "7-9 ring: cold water 4C is enough",
                    8, 80, 0xFF8FA3B0, false);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
