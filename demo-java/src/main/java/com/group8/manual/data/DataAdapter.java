package com.group8.manual.data;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.group8.manual.core.Result.ApiError;
import com.group8.manual.model.Models.Block;
import com.group8.manual.model.Models.Chapter;
import com.group8.manual.model.Models.I18nText;
import com.group8.manual.model.Models.Release;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * L4 数据适配层（设计说明书 2.1 / 2.4 I01）：
 * 隔离 JSON 发布包读取、无环层级校验（≤4级，UR-04）及安全警示优先级排序（警告级固定排章首，UR-03）。
 */
@Repository
public class DataAdapter {

    private final ObjectMapper mapper = new ObjectMapper();
    private Release release;
    private Map<String, Chapter> chaptersById;
    private Map<String, Block> blocksById;
    private Map<String, I18nText> i18nByKey;

    @PostConstruct
    void init() {
        load();
    }

    public void load() {
        Path external = Paths.get("content", "release.json");
        try (InputStream in = Files.exists(external)
                ? Files.newInputStream(external)
                : getClass().getResourceAsStream("/content/release.json")) {
            if (in == null) throw new IOException("release.json not found");
            release = mapper.readValue(in, Release.class);
        } catch (IOException e) {
            throw new IllegalStateException(ApiError.CONTENT_LOAD_FAILED + ": 发布数据缺失或损坏", e);
        }
        if (release.manual() == null || !"published".equals(release.manual().status())) {
            throw new IllegalStateException(ApiError.CONTENT_LOAD_FAILED + ": 仅允许读取已发布状态的数据包（BR-01）");
        }
        validateTree(release.chapters());
        index();
    }

    private void validateTree(List<Chapter> chapters) {
        Map<String, String> parentMap = new HashMap<>();
        for (Chapter c : chapters) parentMap.put(c.chapterId(), c.parentId());
        for (Chapter c : chapters) {
            Set<String> visited = new HashSet<>();
            String cur = c.chapterId();
            int depth = 0;
            while (cur != null) {
                if (!visited.add(cur) || ++depth > 4) {
                    throw new IllegalStateException(ApiError.CONTENT_LOAD_FAILED + ": 章节树存在环路或层级超过4级（UR-04）");
                }
                cur = parentMap.get(cur);
            }
        }
    }

    private void index() {
        chaptersById = new HashMap<>();
        blocksById = new HashMap<>();
        i18nByKey = new HashMap<>();
        for (Chapter c : release.chapters()) chaptersById.put(c.chapterId(), c);
        for (Block b : release.blocks()) blocksById.put(b.blockId(), b);
        for (I18nText t : release.i18n()) i18nByKey.put(t.blockId() + "|" + t.lang(), t);
    }

    public Release release() { return release; }
    public String releaseId() { return release.releaseId(); }

    public Optional<Chapter> chapter(String id) { return Optional.ofNullable(chaptersById.get(id)); }
    public Optional<Block> block(String id) { return Optional.ofNullable(blocksById.get(id)); }

    public Optional<I18nText> text(String blockId, String lang) {
        return Optional.ofNullable(i18nByKey.get(blockId + "|" + lang));
    }

    public List<Chapter> rootChapters() {
        return release.chapters().stream()
                .filter(c -> c.parentId() == null)
                .sorted(Comparator.comparingInt(Chapter::orderNo))
                .toList();
    }

    public List<Chapter> childrenOf(String chapterId) {
        return release.chapters().stream()
                .filter(c -> chapterId.equals(c.parentId()))
                .sorted(Comparator.comparingInt(Chapter::orderNo))
                .toList();
    }

    public int maxChapterDepth() {
        int max = 0;
        for (Chapter c : release.chapters()) {
            int d = 0;
            Chapter cur = c;
            while (cur != null) {
                d++;
                cur = cur.parentId() == null ? null : chaptersById.get(cur.parentId());
            }
            max = Math.max(max, d);
        }
        return max;
    }

    /** UR-03：安全事项按级别排序，warning 条目固定排在章首 */
    public List<Block> blocksOf(String chapterId) {
        return new ArrayList<>(release.blocks().stream()
                .filter(b -> b.chapterId().equals(chapterId))
                .sorted(Comparator.<Block>comparingInt(b -> warningOrder(b.warningLevel()))
                        .thenComparingInt(Block::orderNo))
                .toList());
    }

    private int warningOrder(String level) {
        if (level == null) return 9;
        return switch (level) {
            case "warning" -> 0;
            case "caution" -> 1;
            case "note" -> 2;
            default -> 5;
        };
    }
}
