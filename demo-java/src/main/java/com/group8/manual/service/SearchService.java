package com.group8.manual.service;

import com.group8.manual.core.Result;
import com.group8.manual.core.Result.ApiError;
import com.group8.manual.data.DataAdapter;
import com.group8.manual.model.Models.Block;
import com.group8.manual.model.Models.Chapter;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 领域服务：检索（说明书 3.4）。
 * 索引按 releaseId + lang 缓存；中文规范化后相邻双字匹配，英文小写分词；
 * 排序分 = 5×标题命中 + 2×步骤/FAQ 命中 + 正文命中 + 10×完整短语标记。
 */
@Service
public class SearchService {

    private final DataAdapter data;
    private final Map<String, List<IndexedItem>> cache = new ConcurrentHashMap<>();

    public SearchService(DataAdapter data) { this.data = data; }

    private record IndexedItem(Block block, Chapter chapter, String chapterTitle,
                               String kind, int weight, String raw, String norm) {}

    public record Hit(String chapterId, String blockId, String title, String kind,
                      int hitCount, int score, String snippet) {}

    public record Suggestion(String chapterId, String title) {}

    private String norm(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    private synchronized List<IndexedItem> index(String releaseId, String lang) {
        return cache.computeIfAbsent(releaseId + "|" + lang, k -> build(lang));
    }

    private List<IndexedItem> build(String lang) {
        List<IndexedItem> items = new ArrayList<>();
        for (Chapter ch : data.release().chapters()) {
            String chTitle = titleOf(ch, lang);
            for (Block b : data.blocksOf(ch.chapterId())) {
                var text = data.text(b.blockId(), lang).or(() -> data.text(b.blockId(), "zh-CN"));
                if (text.isEmpty()) continue;
                String kind = switch (b.type()) {
                    case "faq" -> "faq";
                    case "step" -> "step";
                    default -> "body";
                };
                int weight = "faq".equals(kind) || "step".equals(kind) ? 2 : 1;
                String raw = text.get().content();
                items.add(new IndexedItem(b, ch, chTitle, kind, weight, raw, norm(raw)));
            }
            String t = titleOf(ch, lang);
            items.add(new IndexedItem(null, ch, chTitle, "title", 5, t, norm(t)));
        }
        return items;
    }

    private String titleOf(Chapter ch, String lang) {
        var dict = data.release().chapterTitleDict();
        String t = dict.getOrDefault(lang, Map.of()).get(ch.titleKey());
        if (t == null) t = dict.getOrDefault("zh-CN", Map.of()).get(ch.titleKey());
        return t != null ? t : ch.titleKey();
    }

    /** I03 search：空白词不检索；上限100字符（输入保护参数） */
    public Result<List<Hit>> search(String query, String lang, int requestId, int currentRequestId) {
        String q = query == null ? "" : query.trim().replaceAll("\\s+", " ");
        if (q.isEmpty()) return Result.fail(ApiError.EMPTY_QUERY, "请输入关键词", false);
        if (q.length() > 100) q = q.substring(0, 100);
        if (requestId != currentRequestId) return Result.fail(ApiError.NOT_FOUND, "过期请求已丢弃", false);

        String qn = norm(q);
        List<String> terms = new ArrayList<>();
        if ("en".equals(lang)) {
            for (String w : q.toLowerCase(Locale.ROOT).split("\\s+")) if (!w.isBlank()) terms.add(w);
            if (!terms.contains(qn)) terms.add(qn);
        } else {
            for (int i = 0; i + 2 <= qn.length(); i++) terms.add(qn.substring(i, i + 2));
            if (!terms.contains(qn)) terms.add(qn);
        }

        record Scored(IndexedItem item, int score, int count, int first) {}
        List<Scored> scored = new ArrayList<>();
        for (IndexedItem it : index(data.releaseId(), lang)) {
            int score = 0, count = 0, first = it.norm().indexOf(terms.get(0));
            if (it.norm().contains(qn)) score += 10; // 完整短语
            for (String term : terms) {
                int pos = 0, c = 0;
                while ((pos = it.norm().indexOf(term, pos)) != -1) { c++; pos += term.length(); }
                if (c > 0) { score += it.weight() * c; count += c; }
            }
            if (score > 0) scored.add(new Scored(it, score, count, Math.max(0, first)));
        }
        scored.sort(Comparator.comparingInt(Scored::score).reversed()
                .thenComparingInt(s -> s.item().chapter().orderNo())
                .thenComparingInt(s -> s.item().block() == null ? 0 : s.item().block().orderNo()));

        List<Hit> hits = new ArrayList<>();
        for (Scored s : scored.subList(0, Math.min(20, scored.size()))) {
            hits.add(new Hit(s.item().chapter().chapterId(),
                    s.item().block() == null ? null : s.item().block().blockId(),
                    s.item().chapterTitle(), s.item().kind(), s.count(), s.score(),
                    snippet(s.item().raw(), s.first())));
        }
        return Result.ok(hits, data.releaseId());
    }

    /** 摘要：首次命中前后各30字符，字符边界截断 */
    private String snippet(String raw, int first) {
        if (first < 0) first = 0;
        int S = 30;
        int start = Math.max(0, first - S);
        int end = Math.min(raw.length(), first + S + 20);
        return (start > 0 ? "…" : "") + raw.substring(start, end) + (end < raw.length() ? "…" : "");
    }

    /** 3.4.1 无结果推荐：字符词频候选，去重后 1–5 条 */
    public List<Suggestion> suggest(String query, String lang) {
        String qn = norm(query);
        Set<String> chars = new LinkedHashSet<>();
        qn.chars().forEach(c -> chars.add(String.valueOf((char) c)));
        Map<String, Integer> freq = new java.util.HashMap<>();
        for (IndexedItem it : index(data.releaseId(), lang)) {
            if (it.block() == null) continue;
            int n = 0;
            for (String w : chars) {
                int pos = 0;
                while ((pos = it.norm().indexOf(w, pos)) != -1) { n++; pos += w.length(); }
            }
            if (n > 0) freq.merge(it.chapter().chapterId(), n, Integer::sum);
        }
        return freq.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(5)
                .map(e -> {
                    Chapter ch = data.chapter(e.getKey()).orElse(null);
                    return new Suggestion(e.getKey(), ch == null ? e.getKey() : titleOf(ch, lang));
                })
                .toList();
    }
}
