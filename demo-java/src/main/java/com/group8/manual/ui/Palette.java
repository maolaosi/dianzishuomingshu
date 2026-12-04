package com.group8.manual.ui;

import java.awt.Color;

/**
 * 极简无框杂志风调色板（Apple Support / VitePress 设计语言）：
 * 纯白/深邃画布 + 1px 极淡分隔线 + 零描边色带，彻底告别“方框套方框”。
 */
public record Palette(
        boolean dark,
        Color canvas, Color sidebar, Color subtleWash,
        Color hairline, Color hairlineStrong,
        Color ink, Color body, Color muted, Color faint,
        Color accent, Color accentHover, Color accentWash,
        Color ctaBg, Color ctaFg,
        Color warnBg, Color warnBar, Color warnInk,
        Color cautionBg, Color cautionBar, Color cautionInk,
        Color noteBg, Color noteBar, Color noteInk,
        Color flashWash) {

    public static Palette of(boolean dark) {
        if (!dark) {
            return new Palette(
                    false,
                    new Color(0xFFFFFF), new Color(0xFAFBFD), new Color(0xF3F5F8),
                    new Color(0xEEF2F6), new Color(0xE2E8F0),
                    new Color(0x111827), new Color(0x374151), new Color(0x6B7280), new Color(0x9CA3AF),
                    new Color(0x0284C7), new Color(0x0369A1), new Color(0xF0F9FF),
                    new Color(0x111827), new Color(0xFFFFFF),
                    new Color(0xFEF6F6), new Color(0xEF4444), new Color(0xB91C1C),
                    new Color(0xFFFBF0), new Color(0xF59E0B), new Color(0xB45309),
                    new Color(0xF2FBF6), new Color(0x10B981), new Color(0x047857),
                    new Color(0xFEF9C3));
        }
        return new Palette(
                true,
                new Color(0x0D1117), new Color(0x090D13), new Color(0x161D27),
                new Color(0x1E2633), new Color(0x2B3648),
                new Color(0xF0F4F8), new Color(0xCBD5E1), new Color(0x8B98A9), new Color(0x64748B),
                new Color(0x38BDF8), new Color(0x7DD3FC), new Color(0x112236),
                new Color(0x38BDF8), new Color(0x090D13),
                new Color(0x261216), new Color(0xF87171), new Color(0xFCA5A5),
                new Color(0x261E0E), new Color(0xFBBF24), new Color(0xFDE68A),
                new Color(0x0D241B), new Color(0x34D399), new Color(0x6EE7B7),
                new Color(0x332B10));
    }
}
