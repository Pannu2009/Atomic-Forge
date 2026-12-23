package com.arzh.atomicforge.client;

import com.arzh.atomicforge.MachineKind;
import com.arzh.atomicforge.MachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
        // Latest Chahat GUI background per machine kind (adapted to 176x166).
        MachineKind bgKind = menu.machine != null ? menu.machine.kind : MachineKind.BOILER;
        String bgName = switch (bgKind) {
            case BOILER -> "steam_boiler";
            case CONTROLLER -> "accelerator_controller";
            case CHILLER -> "chiller";
            case CRUSHER -> "crusher";
            case COOLING_TANK -> "cooling_tank";
            case WASTE_BIN -> "waste_bin";
            case INPUT_PORT -> "input_port";
            case OUTPUT_PORT -> "output_port";
            case FLUID_OUTPUT_PORT -> "fluid_output_port";
            case PIPE -> "steam_boiler";
        };
        graphics.blit(ResourceLocation.fromNamespaceAndPath("atomicforge", "textures/gui/" + bgName + ".png"),
                x, y, 0, 0, imageWidth, imageHeight, imageWidth, imageHeight);
        // Machine slot frames (menu slots sit at y=35, centred).
        if (menu.machine != null) {
            int slots = menu.machine.kind.slots;
            int startX = 88 - slots * 9;
            for (int i = 0; i < slots; i++) {
                graphics.fill(x + startX + i * 18 - 1, y + 34, x + startX + i * 18 + 17, y + 52, 0xFF10161E);
                graphics.renderOutline(x + startX + i * 18 - 1, y + 34, 18, 18, 0xFF6E8296);
            }
        }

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
        graphics.drawString(font, line, 8, 22, 0xFFBFEFE4, true);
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
