package com.arzh.atomicforge.client;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Shared dark "reactor console" look. All text is drawn without shadow. */
final class GuiTheme {
    static final int TEXT = 0xFFE2E8F0, MUTED = 0xFF8BA0B5, CYAN = 0xFF22D3EE,
        TEAL = 0xFF2DD4BF, BLUE = 0xFF60A5FA, ORANGE = 0xFFFB923C,
        RED = 0xFFF87171, IDLE = 0xFF64748B;
    private GuiTheme() {}

    static void window(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF05080C);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF1F6F82);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF111821);
        g.fill(x + 2, y + 2, x + w - 2, y + 15, 0xFF1A2633);
        g.fill(x + 2, y + 15, x + w - 2, y + 16, CYAN);
    }

    static void card(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF253446);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF18222E);
    }

    static void slot(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF3A5068);
        g.fill(x, y, x + 16, y + 16, 0xFF0B1017);
    }

    static void playerSlots(GuiGraphics g, int x, int y) {
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) slot(g, x + col * 18, y + row * 18);
        for (int col = 0; col < 9; col++) slot(g, x + col * 18, y + 58);
    }

    static void bar(GuiGraphics g, int x, int y, int w, int h, double frac, int colour) {
        g.fill(x, y, x + w, y + h, 0xFF0B1017);
        int filled = (int) (w * Math.max(0, Math.min(1, frac)));
        if (filled > 0) {
            g.fill(x, y, x + filled, y + h, colour);
            g.fill(x, y, x + filled, y + 1, 0x55FFFFFF);
        }
    }

    static void text(GuiGraphics g, Font font, String s, int x, int y, int maxWidth, int colour) {
        g.drawString(font, font.plainSubstrByWidth(s, maxWidth), x, y, colour, false);
    }

    static void right(GuiGraphics g, Font font, String s, int rightX, int y, int colour) {
        g.drawString(font, s, rightX - font.width(s), y, colour, false);
    }

    static void centred(GuiGraphics g, Font font, String s, int cx, int y, int colour) {
        g.drawString(font, s, cx - font.width(s) / 2, y, colour, false);
    }

    /** Status dot and label, right-aligned in the title bar. */
    static void status(GuiGraphics g, Font font, String label, int rightX, int y,
            int maxWidth, int colour) {
        String s = font.plainSubstrByWidth(label, Math.max(0, maxWidth - 9));
        int x = rightX - font.width(s);
        g.drawString(font, s, x, y, TEXT, false);
        g.fill(x - 9, y + 1, x - 3, y + 7, colour);
    }
}
