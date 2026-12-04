package com.group8.manual.service;

import com.group8.manual.data.DataAdapter;
import com.group8.manual.model.Models.I18nText;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/** L3 领域服务：词条与界面文案读取（为增量5多语言预留统一接口） */
@Service
public class I18nService {

    private final DataAdapter data;

    public I18nService(DataAdapter data) { this.data = data; }

    public record TextView(
            String title,
            String content,
            List<String> bullets,
            String position,
            String role,
            String tip) {

        public static TextView of(I18nText t) {
            if (t == null) return new TextView("", "", List.of(), "", "", "");
            return new TextView(
                    nz(t.title()),
                    nz(t.content()),
                    t.bullets() == null ? List.of() : t.bullets(),
                    nz(t.position()),
                    nz(t.role()),
                    nz(t.tip()));
        }

        private static String nz(String s) { return s == null ? "" : s; }
    }

    public TextView text(String blockId, String lang) {
        return data.text(blockId, lang)
                .or(() -> data.text(blockId, "zh-CN"))
                .map(TextView::of)
                .orElseGet(() -> TextView.of(null));
    }

    public String ui(String key, String lang) {
        var dict = data.release().uiDict();
        if (dict == null) return key;
        String v = dict.getOrDefault(lang, Map.of()).get(key);
        if (v == null) v = dict.getOrDefault("zh-CN", Map.of()).get(key);
        return v != null ? v : key;
    }
}
