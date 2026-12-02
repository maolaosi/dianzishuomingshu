package com.group8.manual.service;

import com.group8.manual.data.DataAdapter;
import org.springframework.stereotype.Service;

import java.util.Map;

/** 领域服务：界面词典与正文译文（说明书 3.5，BR-02 缺译文回退） */
@Service
public class I18nService {

    private final DataAdapter data;

    public I18nService(DataAdapter data) { this.data = data; }

    public record TextResult(String content, boolean missing) {}

    /** 按块取译文：缺失时回退默认语言并标记 missing（不得把回退误记为切换失败） */
    public TextResult text(String blockId, String lang) {
        var hit = data.text(blockId, lang);
        if (hit.isPresent()) return new TextResult(hit.get().content(), false);
        var fallback = data.text(blockId, "zh-CN");
        return new TextResult(fallback.map(t -> t.content()).orElse(""), lang != null && !lang.equals("zh-CN") && fallback.isPresent());
    }

    /** 界面词典：uiDict[lang][key]，缺失回退 zh-CN */
    public String ui(String key, String lang) {
        var dict = data.release().uiDict();
        String v = dict.getOrDefault(lang, Map.of()).get(key);
        if (v == null) v = dict.getOrDefault("zh-CN", Map.of()).get(key);
        return v != null ? v : key;
    }
}
