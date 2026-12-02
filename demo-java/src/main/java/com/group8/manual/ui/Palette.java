package com.group8.manual.ui;

import java.awt.Color;

/** 视觉调色板：与 Web 版设计令牌一致（浅色/深色两套） */
public record Palette(
        Color bg, Color panel, Color panelAlt, Color border,
        Color text, Color muted,
        Color brand, Color brandDark, Color brandSoft, Color brandText,
        Color warnBg, Color warnBorder, Color warnText,
        Color cautionBg, Color cautionBorder, Color cautionText,
        Color noteBg, Color noteBorder, Color noteText,
        Color highlight, Color darkScreen, Color darkScreenText) {

    public static Palette of(boolean dark) {
        if (!dark) {
            return new Palette(
                    new Color(0xF4F6FA), new Color(0xFFFFFF), new Color(0xF1F5FB), new Color(0xDDE3EC),
                    new Color(0x1D2733), new Color(0x67707E),
                    new Color(0x10A2E6), new Color(0x0380C4), new Color(0xE3F3FD), new Color(0x06669E),
                    new Color(0xFDF1F0), new Color(0xD93025), new Color(0xB3261E),
                    new Color(0xFDF8EC), new Color(0xE8A100), new Color(0x8A6A10),
                    new Color(0xEEFAF4), new Color(0x1A8F5C), new Color(0x116A45),
                    new Color(0xFFE58F), new Color(0x10151C), new Color(0x9FB2C8));
        }
        return new Palette(
                new Color(0x0B1220), new Color(0x141E2C), new Color(0x1B2739), new Color(0x2A3849),
                new Color(0xE2E8F0), new Color(0x94A3B8),
                new Color(0x35BAF6), new Color(0x7AD2FB), new Color(0x12324B), new Color(0x7AD2FB),
                new Color(0x3A1417), new Color(0xE05252), new Color(0xFCA5A5),
                new Color(0x39290D), new Color(0xE8A100), new Color(0xFCD34D),
                new Color(0x0E2E22), new Color(0x2EBD81), new Color(0x6EE7B7),
                new Color(0x8A6A1E), new Color(0x10151C), new Color(0x9FB2C8));
    }
}
