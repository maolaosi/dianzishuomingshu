package com.group8.manual.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import org.springframework.stereotype.Component;

import javax.swing.UIManager;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.util.Arrays;
import java.util.Map;
import java.util.prefs.Preferences;

/** 外观管理：配置微软雅黑 UI 全局字体与极简细滚动条 */
@Component
public class ThemeManager {

    private static final String PREF_KEY = "pes_theme_v2";
    private final Preferences prefs = Preferences.userNodeForPackage(ThemeManager.class);
    private boolean dark;
    private String fontFamily = "SansSerif";

    public void init(Boolean preferredDark) {
        detectFont();
        FlatLaf.setGlobalExtraDefaults(Map.of(
                "@accentColor", "#0284c7",
                "ScrollBar.width", "7",
                "ScrollBar.thumbArc", "999"
        ));
        this.dark = preferredDark != null ? preferredDark
                : "dark".equals(prefs.get(PREF_KEY, null));
        apply();
    }

    private void detectFont() {
        String[] candidates = {"Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC", "Segoe UI"};
        var installed = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String c : candidates) {
            if (installed.contains(c)) {
                fontFamily = c;
                break;
            }
        }
    }

    public String fontFamily() { return fontFamily; }
    public boolean isDark() { return dark; }

    public void setDark(boolean dark) {
        this.dark = dark;
        prefs.put(PREF_KEY, dark ? "dark" : "light");
        apply();
    }

    private void apply() {
        if (dark) FlatDarkLaf.setup(); else FlatLightLaf.setup();
        UIManager.put("defaultFont", new Font(fontFamily, Font.PLAIN, 13));
        UIManager.put("ScrollBar.thumbInsets", new Insets(1, 1, 1, 1));
    }
}
