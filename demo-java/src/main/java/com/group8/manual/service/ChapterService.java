package com.group8.manual.service;

import com.group8.manual.core.Result;
import com.group8.manual.core.Result.ApiError;
import com.group8.manual.data.DataAdapter;
import com.group8.manual.model.Models.Block;
import com.group8.manual.model.Models.Chapter;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 领域服务：章节数据 → 视图模型（说明书 3.1 ChapterService） */
@Service
public class ChapterService {

    private final DataAdapter data;

    public ChapterService(DataAdapter data) { this.data = data; }

    /** 章节标题：按语言取词典键，缺失回退默认语言，再退 titleKey */
    public String title(Chapter chapter, String lang) {
        var dict = data.release().chapterTitleDict();
        String t = dict.getOrDefault(lang, Map.of()).get(chapter.titleKey());
        if (t == null) t = dict.getOrDefault("zh-CN", Map.of()).get(chapter.titleKey());
        return t != null ? t : chapter.titleKey();
    }

    public record ChapterView(Chapter chapter, String title, List<Block> blocks) {}

    /** I02 getChapter：未知 ID 返回 NOT_FOUND；不跨版本拼接 */
    public Result<ChapterView> render(String chapterId, String lang, int requestId, int currentRequestId) {
        if (requestId != currentRequestId) {
            return Result.fail(ApiError.NOT_FOUND, "过期请求已丢弃", false);
        }
        Chapter ch = data.chapter(chapterId).orElse(null);
        if (ch == null) return Result.fail(ApiError.NOT_FOUND, "章节不存在", false);
        return Result.ok(new ChapterView(ch, title(ch, lang), data.blocksOf(chapterId)), data.releaseId());
    }

    /** C6 面包屑链 */
    public List<String> breadcrumb(String chapterId, String lang) {
        List<String> chain = new ArrayList<>();
        Chapter cur = data.chapter(chapterId).orElse(null);
        while (cur != null) {
            chain.addFirst(title(cur, lang));
            cur = cur.parentId() == null ? null : data.chapter(cur.parentId()).orElse(null);
        }
        return chain;
    }
}
