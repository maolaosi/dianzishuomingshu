package com.group8.manual.config;

import com.group8.manual.data.DataAdapter;
import com.group8.manual.service.AnalyticsService;
import com.group8.manual.service.ChapterService;
import com.group8.manual.service.I18nService;
import com.group8.manual.service.SearchService;
import com.group8.manual.state.ReaderState;
import com.group8.manual.ui.ReaderFrame;
import com.group8.manual.ui.ThemeManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

/**
 * Spring 配置（说明书 2.1 分层）：
 * 界面（ReaderFrame）— 应用协调（ReaderFrame 编排）— 领域服务（*Service）— 数据适配（DataAdapter）。
 */
@Configuration
@ComponentScan("com.group8.manual")
public class AppConfig {

    /** 界面层懒加载：--smoke 无界面自检时不实例化 Swing 组件 */
    @Bean
    @Lazy
    public ReaderFrame readerFrame(DataAdapter data, ChapterService chapters, SearchService search,
                                   I18nService i18n, AnalyticsService analytics,
                                   ReaderState state, ThemeManager theme) {
        return new ReaderFrame(data, chapters, search, i18n, analytics, state, theme);
    }
}
