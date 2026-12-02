package com.group8.manual.ui;

import java.util.HashSet;
import java.util.Set;

/** FAQ 展开状态注册（渲染层视图状态；按 blockId 保持，语言切换不重置） */
final class FaqRegistry {
    private static final Set<String> OPEN = new HashSet<>();
    private FaqRegistry() {}
    static boolean isOpen(String blockId) { return OPEN.contains(blockId); }
    static void setOpen(String blockId, boolean open) {
        if (open) OPEN.add(blockId); else OPEN.remove(blockId);
    }
}
