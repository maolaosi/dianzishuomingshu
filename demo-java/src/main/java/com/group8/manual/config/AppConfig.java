package com.group8.manual.config;

import com.group8.manual.data.DataAdapter;
import com.group8.manual.service.ChapterService;
import com.group8.manual.service.I18nService;
import com.group8.manual.state.ReaderState;
import com.group8.manual.ui.ReaderFrame;
import com.group8.manual.ui.ThemeManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

/**
 * Spring IoC 分层装配配置（设计说明书 2.1）：
 * 界面层（ReaderFrame）— 状态协调层（ReaderState）— 领域服务层（ChapterService/I18nService）— 数据适配层（DataAdapter）。
 */
@Configuration
@ComponentScan("com.group8.manual")
public class AppConfig {

    @Bean
    @Lazy
    public ReaderFrame readerFrame(DataAdapter data, ChapterService chapters,
                                   I18nService i18n, ReaderState state, ThemeManager theme) {
        return new ReaderFrame(data, chapters, i18n, state, theme);
    }
}
