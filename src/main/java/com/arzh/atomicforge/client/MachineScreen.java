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
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 5, 0xFFE8FFF9, false);
        MachineKind kind = menu.machine != null ? menu.machine.kind : null;
        String line = switch (kind == null ? MachineKind.BOILER : kind) {
            case BOILER -> "Steam " + menu.steam() + "  Water " + menu.water();
            case CONTROLLER -> menu.ringSize() >= 7
                    ? "Ring " + menu.ringSize() + "x" + menu.ringSize() + "  Steam " + menu.steam()
                    : "No ring: build 7x7 coils around me";
            case CHILLER -> "Ice + water bucket -> cold water";
            case WASTE_BIN -> "Radioactive waste storage";
            case INPUT_PORT -> "Pushes items into machines";
            case OUTPUT_PORT -> "Pulls finished items out";
            case PIPE -> "Steam pipe";
        };
        graphics.drawString(font, line, 8, 22, 0xFFBFEFE4, false);
        if (kind == MachineKind.CONTROLLER) {
            graphics.drawString(font, "8 coal + cold water + steam -> diamond", 8, 74, 0xFF8FA3B0, false);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
