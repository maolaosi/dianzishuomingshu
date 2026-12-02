package com.group8.manual.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Map;

/**
 * 发布包数据模型（说明书 4.1/4.3：八类实体的阅读侧投影）。
 * 全部使用不可变 record，Jackson 反序列化，未知字段忽略（schema 演进兼容）。
 */
public final class Models {
    private Models() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Release(
            String schemaVersion,
            String releaseId,
            Manual manual,
            List<Chapter> chapters,
            List<Block> blocks,
            List<Media> media,
            List<I18nText> i18n,
            Map<String, Map<String, String>> chapterTitleDict,
            Map<String, Map<String, String>> uiDict,
            Map<String, Boolean> features) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Manual(String manualId, String productName, String model, String purpose,
                         String version, String status, List<Param> parameters) {}

    public record Param(String name, String value) {}

    /** CHAPTER：parentId 自关联构成三级树 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Chapter(String chapterId, String parentId, String titleKey, int orderNo) {}

    /** CONTENT_BLOCK：type = text/image/video/animation/step/faq */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Block(String blockId, String chapterId, String type, String textContent,
                        String mediaId, int orderNo, String stepId, String warningLevel,
                        String topic, String answerBlockId) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Media(String mediaId, String url, String format, Integer duration,
                        Integer width, Integer height, Long sizeBytes, String poster,
                        List<Segment> segments, List<Hotspot> hotspots) {}

    public record Segment(String stepId, Integer from, Integer to, Boolean loop) {}

    /** 结构标注热点，坐标归一化到 0–1 */
    public record Hotspot(double x, double y, String targetBlockId) {}

    /** I18N_TEXT：blockId + lang 唯一 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record I18nText(String textId, String blockId, String lang, String content) {}
}
