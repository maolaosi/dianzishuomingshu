package com.group8.manual.data;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.group8.manual.core.Result.ApiError;
import com.group8.manual.model.Models.Block;
import com.group8.manual.model.Models.Chapter;
import com.group8.manual.model.Models.I18nText;
import com.group8.manual.model.Models.Media;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 数据适配层（说明书 2.1）：隔离发布包存储。
 * 优先读取外部 content/release.json（模拟"发布新版本"），否则读取 classpath 内置发布包。
 */
@Repository
public class DataAdapter {

    private final ObjectMapper mapper = new ObjectMapper();
    private Release release;
    private Map<String, Chapter> chaptersById;
    private Map<String, Block> blocksById;
    private Map<String, Media> mediaById;
    /** key = blockId + "|" + lang */
    private Map<String, I18nText> i18nByKey;

    @PostConstruct
    void init() {
        load();
    }

    void load() {
        Path external = Paths.get("content", "release.json");
        try (InputStream in = Files.exists(external)
                ? Files.newInputStream(external)
                : getClass().getResourceAsStream("/content/release.json")) {
            if (in == null) throw new IOException("release data not found");
            release = mapper.readValue(in, Release.class);
        } catch (IOException e) {
            throw new IllegalStateException(ApiError.CONTENT_LOAD_FAILED + ": 发布数据缺失或损坏", e);
        }
        index();
    }

    private void index() {
        chaptersById = new HashMap<>();
        blocksById = new HashMap<>();
        mediaById = new HashMap<>();
        i18nByKey = new HashMap<>();
        for (Chapter c : release.chapters()) chaptersById.put(c.chapterId(), c);
        for (Block b : release.blocks()) blocksById.put(b.blockId(), b);
        for (Media m : release.media()) mediaById.put(m.mediaId(), m);
        for (I18nText t : release.i18n()) i18nByKey.put(t.blockId() + "|" + t.lang(), t);
    }

    public Release release() { return release; }
    public String releaseId() { return release.releaseId(); }

    public Optional<Block> block(String id) { return Optional.ofNullable(blocksById.get(id)); }
    public Optional<Chapter> chapter(String id) { return Optional.ofNullable(chaptersById.get(id)); }
    public Optional<Media> media(String id) { return Optional.ofNullable(mediaById.get(id)); }

    public Optional<I18nText> text(String blockId, String lang) {
        return Optional.ofNullable(i18nByKey.get(blockId + "|" + lang));
    }

    /** 三级目录树：一级章节（无父章），childrenOf 取排序后的子章 */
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

    /** 章节可见块（跳过 FAQ 答案块，答案由 FAQ 条目展开渲染） */
    public List<Block> blocksOf(String chapterId) {
        List<Block> list = new ArrayList<>(release.blocks().stream()
                .filter(b -> b.chapterId().equals(chapterId))
                .sorted(Comparator.comparingInt(Block::orderNo))
                .toList());
        return list;
    }

    public List<String> faqAnswerIdsOf(String chapterId) {
        return release.blocks().stream()
                .filter(b -> b.chapterId().equals(chapterId) && "faq".equals(b.type()))
                .map(Block::answerBlockId)
                .toList();
    }

    public List<Block> faqBlocksOf(String chapterId) {
        return release.blocks().stream()
                .filter(b -> b.chapterId().equals(chapterId) && "faq".equals(b.type()))
                .sorted(Comparator.comparingInt(Block::orderNo))
                .toList();
    }
}
