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

/** L3 领域服务：章节视图转换与层级路径计算（设计说明书 3.1 ChapterService） */
@Service
public class ChapterService {

    private final DataAdapter data;

    public ChapterService(DataAdapter data) { this.data = data; }

    public String title(Chapter chapter, String lang) {
        var dict = data.release().chapterTitleDict();
        String t = dict.getOrDefault(lang, Map.of()).get(chapter.titleKey());
        if (t == null) t = dict.getOrDefault("zh-CN", Map.of()).get(chapter.titleKey());
        return t != null ? t : chapter.titleKey();
    }

    public record ChapterView(Chapter chapter, String title, List<Block> blocks) {}
    public record Crumb(String chapterId, String title) {}

    public Result<ChapterView> render(String chapterId, String lang, int requestId, int currentRequestId) {
        if (requestId != currentRequestId) {
            return Result.fail(ApiError.NOT_FOUND, "过期请求已丢弃", false);
        }
        Chapter ch = data.chapter(chapterId).orElse(null);
        if (ch == null) return Result.fail(ApiError.NOT_FOUND, "章节不存在", false);
        return Result.ok(new ChapterView(ch, title(ch, lang), data.blocksOf(chapterId)), data.releaseId());
    }

    public List<Crumb> breadcrumbs(String chapterId, String lang) {
        List<Crumb> chain = new ArrayList<>();
        Chapter cur = data.chapter(chapterId).orElse(null);
        while (cur != null) {
            chain.addFirst(new Crumb(cur.chapterId(), title(cur, lang)));
            cur = cur.parentId() == null ? null : data.chapter(cur.parentId()).orElse(null);
        }
        return chain;
    }
}
