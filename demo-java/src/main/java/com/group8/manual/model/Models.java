package com.group8.manual.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Map;

/**
 * 发布包数据模型（说明书 2.7 / 4.1：在增量1建立稳定主键语义，向后兼容后续增量演进）。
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
            List<I18nText> i18n,
            Map<String, Map<String, String>> chapterTitleDict,
            Map<String, Map<String, String>> uiDict,
            Map<String, Boolean> features) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Manual(
            String manualId,
            String productName,
            String model,
            String purpose,
            String scope,
            String version,
            String status,
            List<Highlight> highlights,
            List<Param> parameters) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Highlight(String value, String label) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Param(String name, String value) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Chapter(String chapterId, String parentId, String titleKey, int orderNo) {}

    /** CONTENT_BLOCK（增量1启用 text / part / list / step_text；后续增量无缝扩展 image / video / faq） */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Block(
            String blockId,
            String chapterId,
            String type,
            int orderNo,
            String warningLevel,
            Integer partIndex,
            List<String> frames) {}

    /** I18N_TEXT：支持正文、要点列表（UR-04）及部件“位置—作用—操作提示”三要素（UR-02） */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record I18nText(
            String textId,
            String blockId,
            String lang,
            String title,
            String content,
            List<String> bullets,
            String position,
            String role,
            String tip) {}
}
