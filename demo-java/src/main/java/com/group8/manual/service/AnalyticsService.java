package com.group8.manual.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 领域服务：异步统计与反馈（说明书 3.7）。
 * Web 版先写 IndexedDB 再批量补传；桌面版直接追加本地 JSONL 日志（eventId 幂等键），
 * 写入失败不阻断阅读。反馈先落盘为 pending，确认后置为 acked。
 */
@Service
public class AnalyticsService {

    private static final Path LOG_DIR = Paths.get("logs");
    private static final Path EVENT_LOG = LOG_DIR.resolve("events.jsonl");
    private static final Path FEEDBACK_FILE = LOG_DIR.resolve("feedback.json");

    private final ObjectMapper mapper = new ObjectMapper();
    private final String sessionId = "s-" + UUID.randomUUID().toString().substring(0, 8);

    public String sessionId() { return sessionId; }

    /** I06 recordEvent：eventId 为投递幂等键 */
    public void recordEvent(String eventType, Map<String, Object> payload) {
        try {
            Files.createDirectories(LOG_DIR);
            ObjectNode node = mapper.createObjectNode();
            node.put("eventId", "e-" + UUID.randomUUID().toString().substring(0, 10));
            node.put("eventType", eventType);
            node.put("sessionId", sessionId);
            node.put("ts", Instant.now().toString());
            if (payload != null) payload.forEach((k, v) -> node.set(k, mapper.valueToTree(v)));
            Files.writeString(EVENT_LOG, mapper.writeValueAsString(node) + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            System.out.println("[event] " + eventType + " " + payload);
        } catch (IOException e) {
            System.err.println("[analytics] 本地写入失败（不阻断阅读）: " + e.getMessage());
        }
    }

    /** I06 submitFeedback：10–500字校验后本地落盘，状态 pending */
    public String saveFeedback(String chapterId, String content) throws IOException {
        Files.createDirectories(LOG_DIR);
        ArrayNode list = readFeedback();
        String id = "f-" + UUID.randomUUID().toString().substring(0, 10);
        ObjectNode fb = mapper.createObjectNode();
        fb.put("feedbackId", id);
        fb.put("chapterId", chapterId);
        fb.put("content", content);
        fb.put("submitTime", Instant.now().toString());
        fb.put("syncState", "pending");
        list.add(fb);
        mapper.writerWithDefaultPrettyPrinter().writeValue(FEEDBACK_FILE.toFile(), list);
        return id;
    }

    /** 收到网关确认后调用：pending → acked */
    public void ackFeedback(String feedbackId) {
        try {
            ArrayNode list = readFeedback();
            for (JsonNode n : list) {
                if (n.path("feedbackId").asText().equals(feedbackId)) ((ObjectNode) n).put("syncState", "acked");
            }
            mapper.writerWithDefaultPrettyPrinter().writeValue(FEEDBACK_FILE.toFile(), list);
        } catch (IOException e) {
            System.err.println("[analytics] 反馈确认失败: " + e.getMessage());
        }
    }

    public ArrayNode readFeedback() throws IOException {
        if (!Files.exists(FEEDBACK_FILE)) return mapper.createArrayNode();
        return (ArrayNode) mapper.readTree(Files.readString(FEEDBACK_FILE, StandardCharsets.UTF_8));
    }

    /** 演示辅助：导出当前事件队列摘要 */
    public Map<String, Object> dumpSummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("sessionId", sessionId);
        try {
            summary.put("eventCount", Files.exists(EVENT_LOG) ? Files.readAllLines(EVENT_LOG).size() : 0);
        } catch (IOException e) { summary.put("eventCount", -1); }
        return summary;
    }
}
