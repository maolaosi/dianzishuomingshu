package com.group8.manual;

import com.group8.manual.config.AppConfig;
import com.group8.manual.data.DataAdapter;
import com.group8.manual.model.Models.Block;
import com.group8.manual.service.I18nService;
import com.group8.manual.ui.EditorialKit;
import com.group8.manual.ui.ReaderFrame;
import com.group8.manual.ui.ThemeManager;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 产品电子说明书系统 — 增量 1（基础文字说明书：UR-01 ~ UR-04）启动入口。
 * 运行参数：
 *   --smoke              无界面自动化验收（校验 UR-01 ~ UR-04 全部量化指标）
 *   --shot=<out.png>     渲染主界面离屏保存 PNG 后退出
 *   --chapter=<id>       启动后打开指定章节
 *   --anchor=<blockId>   启动后自动定位并高亮指定段落（验证 UR-02）
 *   --dark / --light     指定初始浅色或深色主题
 */
public final class Main {

    public static void main(String[] args) throws Exception {
        Map<String, String> opts = parse(args);

        if (opts.containsKey("smoke")) {
            System.exit(runSmoke());
            return;
        }

        Boolean dark = opts.containsKey("dark") ? Boolean.TRUE : opts.containsKey("light") ? Boolean.FALSE : null;

        SwingUtilities.invokeAndWait(() -> {
            AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(AppConfig.class);
            ctx.getBean(ThemeManager.class).init(dark);
            ReaderFrame frame = ctx.getBean(ReaderFrame.class);
            frame.setVisible(true);

            if (opts.containsKey("chapter")) {
                frame.openChapter(opts.get("chapter"), opts.get("anchor"));
            }

            if (opts.containsKey("shot")) {
                String out = opts.get("shot");
                Timer t = new Timer(900, e -> {
                    try {
                        File target = new File(out);
                        if (target.getParentFile() != null) target.getParentFile().mkdirs();
                        int w = Math.max(frame.getWidth(), 1280), h = Math.max(frame.getHeight(), 820);
                        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                        Graphics2D g = img.createGraphics();
                        frame.printAll(g);
                        g.dispose();
                        ImageIO.write(img, "png", target);
                        System.out.println("[shot] saved " + out);
                    } catch (Exception ex) {
                        System.err.println("[shot] failed: " + ex.getMessage());
                    } finally {
                        frame.dispose();
                        System.exit(0);
                    }
                });
                t.setRepeats(false);
                t.start();
            }
        });
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> opts = new HashMap<>();
        for (String a : args) {
            if (a.equals("--smoke")) opts.put("smoke", "1");
            else if (a.equals("--dark")) opts.put("dark", "1");
            else if (a.equals("--light")) opts.put("light", "1");
            else if (a.startsWith("--shot=")) opts.put("shot", a.substring(7));
            else if (a.startsWith("--chapter=")) opts.put("chapter", a.substring(10));
            else if (a.startsWith("--anchor=")) opts.put("anchor", a.substring(9));
        }
        return opts;
    }

    /** 增量 1 无头验收自检（逐条核验 SRS 表 3-2 与表 3-8 UR-01 ~ UR-04） */
    private static int runSmoke() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(AppConfig.class)) {
            DataAdapter data = ctx.getBean(DataAdapter.class);
            I18nService i18n = ctx.getBean(I18nService.class);

            var m = data.release().manual();
            check("V-00 发布包已发布状态加载成功", data.releaseId().startsWith("r-") && "published".equals(m.status()));
            check("V-01a [UR-01] 产品名称、型号与用途完整", !m.productName().isBlank() && !m.model().isBlank() && !m.purpose().isBlank());
            check("V-01b [UR-01] 主要技术参数不少于 8 项（实配 " + m.parameters().size() + " 项）", m.parameters().size() >= 8);

            List<Block> parts = data.blocksOf("c-parts").stream().filter(b -> "part".equals(b.type())).toList();
            boolean allTriplesComplete = !parts.isEmpty() && parts.stream().allMatch(b -> {
                var t = i18n.text(b.blockId(), "zh-CN");
                return !t.title().isBlank() && !t.position().isBlank() && !t.role().isBlank() && !t.tip().isBlank();
            });
            check("V-02 [UR-02] 部件说明覆盖全部核心部件（共 " + parts.size() + " 项）且均含位置/作用/操作提示三项", allTriplesComplete);

            List<Block> safety = data.blocksOf("c-safety");
            Set<String> levels = safety.stream().map(Block::warningLevel).collect(Collectors.toSet());
            boolean warningFirst = !safety.isEmpty() && "warning".equals(safety.get(0).warningLevel());
            check("V-03a [UR-03] 安全注意事项独立成章且覆盖 warning/caution/note 三级",
                    data.chapter("c-safety").isPresent()
                            && levels.containsAll(Set.of("warning", "caution", "note")));
            check("V-03b [UR-03] 警告级（warning）条目固定排在安全章首位", warningFirst);

            check("V-04 [UR-04] 章节树无环且深度 ≤ 4 级（当前最大深度 " + data.maxChapterDepth() + " 级），正文行距 ≥ 1.5 倍",
                    data.maxChapterDepth() <= 4 && (1.0f + EditorialKit.LINE_SPACING_EXTRA) >= 1.5f);

            List<Block> cards = data.release().blocks().stream().filter(b -> "func_card".equals(b.type())).toList();
            boolean framesOk = !cards.isEmpty() && cards.stream().allMatch(b -> b.frames() != null && !b.frames().isEmpty()
                    && b.frames().stream().allMatch(f -> Main.class.getResource("/" + f) != null));
            check("V-06 [UR-06] 功能卡片 " + cards.size() + " 张，每张均配示意图且图片资源可加载", framesOk);
            boolean stepsOk = cards.stream().allMatch(b -> {
                var t = i18n.text(b.blockId(), "zh-CN");
                return t.bullets() != null && !t.bullets().isEmpty() && t.bullets().size() <= 4
                        && (b.frames().size() == 1 || b.frames().size() == t.bullets().size());
            });
            check("V-06b [UR-06] 每张卡片步骤 ≤ 4 步，图号与步骤号一一对应", stepsOk);
            boolean shortOk = cards.stream().allMatch(b -> i18n.text(b.blockId(), "zh-CN").bullets().stream().allMatch(s -> s.length() <= 40));
            check("V-04b [UR-04] 步骤短句化：每步 ≤ 40 字", shortOk);

            System.out.println("[smoke] INCREMENT 1 + 2 ALL PASS");
            return 0;
        } catch (Exception e) {
            System.err.println("[smoke] FAILED: " + e.getMessage());
            e.printStackTrace();
            return 1;
        }
    }

    private static void check(String label, boolean ok) {
        System.out.println((ok ? "[PASS] " : "[FAIL] ") + label);
        if (!ok) throw new AssertionError(label);
    }

    private Main() {}
}
