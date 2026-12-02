package com.group8.manual.state;

import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/** 阅读状态（说明书 3.3 ReaderState） */
@Component
public class ReaderState {
    /** 每次异步/重入操作递增，过期结果不渲染 */
    private final AtomicInteger requestId = new AtomicInteger(0);

    private volatile String releaseId;
    private volatile String lang = "zh-CN";
    private volatile String chapterId;
    /** FAQ 展开状态按条目 ID 保持 */
    private final Set<String> expandedFaqIds = new HashSet<>();

    public int nextRequestId() { return requestId.incrementAndGet(); }
    public int currentRequestId() { return requestId.get(); }

    public String releaseId() { return releaseId; }
    public void releaseId(String v) { this.releaseId = v; }
    public String lang() { return lang; }
    public void lang(String v) { this.lang = v; }
    public String chapterId() { return chapterId; }
    public void chapterId(String v) { this.chapterId = v; }

    public Set<String> expandedFaqIds() { return expandedFaqIds; }
}
