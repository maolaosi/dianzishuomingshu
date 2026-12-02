package com.group8.manual.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.FlatLaf;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.prefs.Preferences;

/** 外观管理：FlatLaf 社区主题，浅色/深色切换并持久化（对应 Web 版深色模式） */
@Component
public class ThemeManager {

    private static final String PREF_KEY = "pes_theme";
    private final Preferences prefs = Preferences.userNodeForPackage(ThemeManager.class);
    private boolean dark;

    public void init(Boolean preferredDark) {
        FlatLaf.setGlobalExtraDefaults(Map.of("@accentColor", "#0e86d4"));
        this.dark = preferredDark != null ? preferredDark
                : "dark".equals(prefs.get(PREF_KEY, null));
        apply();
    }

    public boolean isDark() { return dark; }

    public void setDark(boolean dark) {
        this.dark = dark;
        prefs.put(PREF_KEY, dark ? "dark" : "light");
        apply();
    }

    private void apply() {
        if (dark) FlatDarkLaf.setup(); else FlatLightLaf.setup();
    }
}
