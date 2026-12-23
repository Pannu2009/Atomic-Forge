package com.arzh.atomicforge.client;

import com.arzh.atomicforge.MachineKind;
import com.arzh.atomicforge.MachineMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

// Own clean tech GUI: dark panel, tank gauges on both sides, labelled
// slots around a progress arrow, player inventory below. Everything is
// drawn in code at fixed positions so text can never overlap slots/bars.
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private static final int PANEL = 0xFF232B36;
    private static final int PANEL_DARK = 0xFF171E28;
    private static final int HEADER = 0xFF2C3746;
    private static final int BORDER = 0xFF3FD2C0;
    private static final int BORDER_DIM = 0xFF46586B;
    private static final int SLOT_BG = 0xFF10161E;
    private static final int TEXT = 0xFFE8F4F2;
    private static final int MUTED = 0xFF9FB4C4;
    private static final int ACCENT = 0xFF3FD2C0;

    private record Gauge(String label, int amount, int cap, int color) { }

    public MachineScreen(MachineMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 196;
        imageHeight = 202;
    }

    private MachineKind kind() {
        return menu.machine != null ? menu.machine.kind : MachineKind.BOILER;
    }

    private Gauge leftGauge() {
        return switch (kind()) {
            case BOILER, CHILLER, WATER_PUMP -> new Gauge("Water", menu.water(), 10000, 0xFF3C7BD4);
            case CONTROLLER -> new Gauge(menu.coolantCode() == 2 ? "Ice" : "Cold",
                    menu.coolant(), 10000, menu.coolantCode() == 2 ? 0xFFBFEFFF : 0xFF7FD4FF);
            case COOLING_TANK -> new Gauge("Tank", menu.storage(), menu.storageCap(), 0xFF7FD4FF);
            case HEAT_GENERATOR -> new Gauge("FE", menu.energy(), menu.energyCap(), 0xFFFFC94D);
            default -> null;
        };
    }

    private Gauge rightGauge() {
        return switch (kind()) {
            case BOILER -> new Gauge("Steam", menu.steam(),
                    Math.max(1, kind().steamCap), 0xFFD8E6EE);
            case CHILLER -> new Gauge(menu.coolantCode() == 2 ? "Ice" : "Cold",
                    menu.coolant(), 10000, menu.coolantCode() == 2 ? 0xFFBFEFFF : 0xFF7FD4FF);
            case CONTROLLER, FLUID_OUTPUT_PORT -> new Gauge("Hot", menu.scalding(), 10000, 0xFFFF9A3C);
            case WATER_PUMP -> new Gauge("FE", menu.energy(), menu.energyCap(), 0xFFFFC94D);
            default -> null;
        };
    }

    private String[] slotLabels() {
        return switch (kind()) {
            case BOILER -> new String[]{"Fuel", "Water"};
            case CONTROLLER -> new String[]{"Input", "Coolant", "Output", "Waste"};
            case CHILLER -> new String[]{"Catalyst", "Water", "Empty", "Out"};
            case CRUSHER -> new String[]{"Ice", "Crushed", "Crushed"};
            case COOLING_TANK -> new String[]{"Bucket", "Out", "Upgrade"};
            case FLUID_OUTPUT_PORT, WATER_PUMP -> new String[]{"Empty", "Filled"};
            case INPUT_PORT -> new String[]{"Input"};
            case HEAT_GENERATOR -> new String[]{"Lava"};
            case OUTPUT_PORT -> new String[]{"Output"};
            default -> new String[0];
        };
    }

    private List<String> statusLines() {
        List<String> lines = new ArrayList<>();
        switch (kind()) {
            case BOILER -> lines.add("Steam " + menu.steam() + " / " + kind().steamCap);
            case CONTROLLER -> {
                if (menu.ringSize() >= 7) {
                    lines.add("Ring " + menu.ringSize() + "x" + menu.ringSize()
                            + " formed  Steam " + menu.steam());
                    lines.add(menu.ringSize() >= 11
                            ? "Needs ice water -15C" : "Cold water 4C is enough");
                } else {
                    lines.add("No ring yet");
                    lines.add("Core centre, controller outside");
                }
            }
            case CHILLER -> {
                lines.add("Steam " + menu.steam() + "  Charge " + menu.charge());
                lines.add("Snow / ice makes cold water");
            }
            case CRUSHER -> lines.add("1 ice = 24 crushed ice");
            case COOLING_TANK -> lines.add(menu.storage() + " / " + menu.storageCap() + " mb");
            case FLUID_OUTPUT_PORT -> lines.add("Scalding water 85C");
            case WATER_PUMP -> lines.add("Beside water + FE = endless supply");
            case HEAT_GENERATOR -> lines.add("FE " + menu.energy() + " / " + menu.energyCap());
            case FE_CABLE -> lines.add("FE cable");
            case WASTE_BIN -> lines.add("Radioactive waste only");
            case INPUT_PORT -> lines.add("Pushes items into machines");
            case OUTPUT_PORT -> lines.add("Pulls finished items out");
            case PIPE -> lines.add("Steam pipe");
        }
        return lines;
    }

    private boolean showProgress() {
        return switch (kind()) {
            case CONTROLLER, CHILLER, CRUSHER -> true;
            default -> false;
        };
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        // Panel + header.
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PANEL);
        graphics.fill(x, y, x + imageWidth, y + 16, HEADER);
        graphics.renderOutline(x, y, imageWidth, imageHeight, BORDER_DIM);
        graphics.fill(x, y + 16, x + imageWidth, y + 17, BORDER);
        if (kind() != MachineKind.CONTROLLER) {
            graphics.fill(x + 8, y + 106, x + imageWidth - 8, y + 107, BORDER_DIM);
        }
        // Atom mark in the header (simple pixel orbit + core).
        int cx = x + imageWidth - 14;
        int cy = y + 8;
        graphics.fill(cx - 1, cy - 1, cx + 2, cy + 2, ACCENT);
        graphics.fill(cx - 6, cy, cx - 4, cy + 1, ACCENT);
        graphics.fill(cx + 5, cy, cx + 7, cy + 1, ACCENT);
        graphics.fill(cx, cy - 6, cx + 1, cy - 4, ACCENT);
        graphics.fill(cx, cy + 5, cx + 1, cy + 7, ACCENT);

        if (kind() == MachineKind.CONTROLLER) {
            renderControllerInfo(graphics, x, y);
            return;
        }
        drawGauge(graphics, x + 8, y + 34, leftGauge());
        drawGauge(graphics, x + imageWidth - 24, y + 34, rightGauge());

        // Machine slot frames at the exact menu positions.
        int[][] positions = MachineMenu.slotPositions(kind());
        for (int[] pos : positions) {
            slotFrame(graphics, x + pos[0], y + pos[1]);
        }
        // Player inventory + hotbar frames.
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slotFrame(graphics, x + 17 + col * 18, y + 122 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            slotFrame(graphics, x + 17 + col * 18, y + 180);
        }

        if (showProgress()) {
            drawArrow(graphics, x + 82, y + 60);
        }
        // Thin steam bar under the machine area for steam users whose
        // side gauges show fluids instead.
        if (kind() == MachineKind.CONTROLLER || kind() == MachineKind.CHILLER) {
            int cap = Math.max(1, kind().steamCap);
            int w = Math.min(116, menu.steam() * 116 / cap);
            graphics.fill(x + 40, y + 101, x + 156, y + 105, SLOT_BG);
            graphics.fill(x + 40, y + 101, x + 40 + w, y + 105, 0xFFD8E6EE);
            graphics.renderOutline(x + 40, y + 101, 116, 4, BORDER_DIM);
        }
    }

    // Controller: info only. No item slots, no player inventory.
    // Feed it through ring ports or pipes.
    private void renderControllerInfo(GuiGraphics graphics, int x, int y) {
        drawGauge(graphics, x + 8, y + 34, leftGauge());
        drawGauge(graphics, x + imageWidth - 24, y + 34, rightGauge());
        // Mini ring diagram: square beam, core centre, controller outside.
        int rx = x + 58;
        int ry = y + 32;
        int rs = 80;
        graphics.fill(rx, ry, rx + rs, ry + 4, ACCENT);
        graphics.fill(rx, ry + rs - 4, rx + rs, ry + rs, ACCENT);
        graphics.fill(rx, ry, rx + 4, ry + rs, ACCENT);
        graphics.fill(rx + rs - 4, ry, rx + rs, ry + rs, ACCENT);
        int cx = rx + rs / 2;
        int cy = ry + rs / 2;
        graphics.fill(cx - 7, cy - 7, cx + 7, cy + 7, PANEL_DARK);
        graphics.renderOutline(cx - 7, cy - 7, 14, 14, ACCENT);
        graphics.fill(cx - 2, cy - 2, cx + 3, cy + 3, ACCENT);
        // Controller dot below the ring.
        graphics.fill(cx - 5, ry + rs + 6, cx + 5, ry + rs + 14, HEADER);
        graphics.renderOutline(cx - 5, ry + rs + 6, 10, 8, ACCENT);
        if (menu.ringSize() < 7) {
            // Dim the beam when no ring is formed.
            graphics.fill(rx, ry, rx + rs, ry + rs, 0xAA232B36);
        }
        // Steam bar + progress bar, full width under the diagram.
        int steamCap = Math.max(1, kind().steamCap);
        int steamW = Math.min(156, menu.steam() * 156 / steamCap);
        graphics.fill(x + 20, y + 142, x + 176, y + 148, SLOT_BG);
        graphics.fill(x + 20, y + 142, x + 20 + steamW, y + 148, 0xFFD8E6EE);
        graphics.renderOutline(x + 20, y + 142, 156, 6, BORDER_DIM);
        int progW = Math.min(156, menu.progress() * 156 / menu.maxProgress());
        graphics.fill(x + 20, y + 162, x + 176, y + 170, SLOT_BG);
        graphics.fill(x + 20, y + 162, x + 20 + progW, y + 170, ACCENT);
        graphics.renderOutline(x + 20, y + 162, 156, 8, BORDER_DIM);
    }

    private void renderControllerLabels(GuiGraphics graphics) {
        String status = menu.ringSize() >= 7
                ? "Ring " + menu.ringSize() + "x" + menu.ringSize() + " formed"
                : "No ring formed";
        graphics.drawString(font, status,
                (imageWidth - font.width(status)) / 2, 20, MUTED, false);
        Gauge left = leftGauge();
        Gauge right = rightGauge();
        if (left != null) {
            graphics.drawString(font, left.label(),
                    16 - font.width(left.label()) / 2, 98, MUTED, false);
            String amt = left.amount() + "mb";
            graphics.drawString(font, amt, 16 - font.width(amt) / 2, 108, MUTED, false);
        }
        if (right != null) {
            graphics.drawString(font, right.label(),
                    imageWidth - 16 - font.width(right.label()) / 2, 98, MUTED, false);
            String amt = right.amount() + "mb";
            graphics.drawString(font, amt,
                    imageWidth - 16 - font.width(amt) / 2, 108, MUTED, false);
        }
        String hint = menu.ringSize() >= 11 ? "Ice water -15C" : "Cold water 4C is enough";
        graphics.drawString(font, hint,
                (imageWidth - font.width(hint)) / 2, 126, MUTED, false);
        graphics.drawString(font, "Steam " + menu.steam() + " / " + kind().steamCap,
                20, 132, MUTED, false);
        String pct = menu.progress() > 0
                ? "Working " + (menu.progress() * 100 / menu.maxProgress()) + "%" : "Idle";
        graphics.drawString(font, pct, 20, 152, ACCENT, false);
        String ports = "Ports " + menu.ports() + " / "
                + (menu.ringSize() >= 7 ? 4 * (menu.ringSize() - 2) : 20)
                + " anywhere";
        graphics.drawString(font, ports,
                imageWidth - 20 - font.width(ports), 152, MUTED, false);
        String feed = "Feed via ring ports / pipes";
        graphics.drawString(font, feed,
                (imageWidth - font.width(feed)) / 2, 182, MUTED, false);
    }

    private void slotFrame(GuiGraphics graphics, int sx, int sy) {
        graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, SLOT_BG);
        graphics.renderOutline(sx - 1, sy - 1, 18, 18, BORDER_DIM);
    }

    private void drawGauge(GuiGraphics graphics, int gx, int gy, Gauge gauge) {
        int w = 16;
        int h = 62;
        graphics.fill(gx, gy, gx + w, gy + h, PANEL_DARK);
        graphics.renderOutline(gx, gy, w, h, BORDER_DIM);
        if (gauge == null) {
            graphics.fill(gx + 3, gy + 3, gx + w - 3, gy + h - 3, 0xFF1D2632);
            return;
        }
        int fillH = Math.min(h - 2, gauge.amount() * (h - 2) / Math.max(1, gauge.cap()));
        if (fillH > 0) {
            graphics.fill(gx + 1, gy + h - 1 - fillH, gx + w - 1, gy + h - 1, gauge.color());
        }
        // Tick marks every quarter.
        for (int i = 1; i < 4; i++) {
            int ty = gy + h * i / 4;
            graphics.fill(gx + 1, ty, gx + 5, ty + 1, 0xFF0A0F14);
            graphics.fill(gx + w - 5, ty, gx + w - 1, ty + 1, 0xFF0A0F14);
        }
    }

    private void drawArrow(GuiGraphics graphics, int ax, int ay) {
        int w = 32;
        int filled = Math.min(w, menu.progress() * w / menu.maxProgress());
        // Shaft + head outline, filled left to right with progress.
        graphics.fill(ax, ay + 3, ax + 22, ay + 8, SLOT_BG);
        for (int i = 0; i < 6; i++) {
            graphics.fill(ax + 22 + i, ay + i, ax + 23 + i, ay + 11 - i, SLOT_BG);
        }
        if (filled > 0) {
            int shaft = Math.min(22, filled);
            graphics.fill(ax, ay + 3, ax + shaft, ay + 8, ACCENT);
            for (int i = 0; i < Math.min(6, filled - 22); i++) {
                graphics.fill(ax + 22 + i, ay + i, ax + 23 + i, ay + 11 - i, ACCENT);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 4, TEXT, false);
        if (kind() == MachineKind.CONTROLLER) {
            renderControllerLabels(graphics);
            return;
        }
        List<String> lines = statusLines();
        if (!lines.isEmpty()) {
            String line = lines.get(0);
            int lx = (imageWidth - font.width(line)) / 2;
            graphics.drawString(font, line, lx, 20, MUTED, false);
        }
        if (lines.size() > 1) {
            String hint = lines.get(1);
            int hx = (imageWidth - font.width(hint)) / 2;
            graphics.drawString(font, hint, hx, 90, MUTED, false);
        }
        // Gauge labels under each gauge.
        Gauge left = leftGauge();
        Gauge right = rightGauge();
        if (left != null) {
            graphics.drawString(font, left.label(),
                    16 - font.width(left.label()) / 2, 98, MUTED, false);
        }
        if (right != null) {
            graphics.drawString(font, right.label(),
                    imageWidth - 16 - font.width(right.label()) / 2, 98, MUTED, false);
        }
        // Slot labels above each machine slot.
        String[] labels = slotLabels();
        int[][] positions = MachineMenu.slotPositions(kind());
        for (int i = 0; i < labels.length && i < positions.length; i++) {
            int lx = positions[i][0] + 8 - font.width(labels[i]) / 2;
            graphics.drawString(font, labels[i], lx, positions[i][1] - 11, MUTED, false);
        }
        if (showProgress() && menu.progress() > 0) {
            String pct = (menu.progress() * 100 / menu.maxProgress()) + "%";
            graphics.drawString(font, pct, 98 - font.width(pct) / 2, 76, ACCENT, false);
        }
        graphics.drawString(font, playerInventoryTitle, 17, 110, MUTED, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        // Gauge tooltips with exact amounts.
        gaugeTooltip(graphics, mouseX, mouseY, leftPos + 8, leftGauge());
        gaugeTooltip(graphics, mouseX, mouseY, leftPos + imageWidth - 24, rightGauge());
        renderTooltip(graphics, mouseX, mouseY);
    }

    private void gaugeTooltip(GuiGraphics graphics, int mouseX, int mouseY, int gx, Gauge gauge) {
        if (gauge == null) return;
        int gy = topPos + 34;
        if (mouseX >= gx && mouseX < gx + 16 && mouseY >= gy && mouseY < gy + 62) {
            graphics.renderTooltip(font,
                    Component.literal(gauge.label() + ": " + gauge.amount() + " / " + gauge.cap() + " mb"),
                    mouseX, mouseY);
        }
    }
}
