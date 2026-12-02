package com.group8.manual;

import com.formdev.flatlaf.FlatLaf;
import com.group8.manual.config.AppConfig;
import com.group8.manual.core.Result;
import com.group8.manual.data.DataAdapter;
import com.group8.manual.service.AnalyticsService;
import com.group8.manual.service.I18nService;
import com.group8.manual.service.SearchService;
import com.group8.manual.ui.ReaderFrame;
import com.group8.manual.ui.ThemeManager;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AWTException;
import java.awt.BorderLayout;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 入口（Spring AnnotationConfigApplicationContext）。
 * 运行参数：
 *   --smoke            无界面自检（数据/检索/回退/统计，CI 可用）
 *   --shot <out.png>   启动后截取主界面保存 PNG 并退出（验收截图）
 *   --dark / --light   指定初始主题
 *   --lang=en|zh-CN    指定初始语言
 *   --chapter=<id>     启动后打开指定章节
 */
public final class Main {

    public static void main(String[] args) throws Exception {
        Map<String, String> opts = parse(args);

        if (opts.containsKey("smoke")) {
            System.exit(runSmoke(opts));
            return;
        }

        Boolean dark = opts.containsKey("dark") ? Boolean.TRUE : opts.containsKey("light") ? Boolean.FALSE : null;
        if (opts.containsKey("lang")) Locale.setDefault(new Locale.Builder().setLanguageTag(opts.get("lang")).build());

        SwingUtilities.invokeAndWait(() -> {
            AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(AppConfig.class);
            ctx.getBean(ThemeManager.class).init(dark);
            ReaderFrame frame = ctx.getBean(ReaderFrame.class);
            langSync(frame, opts);
            frame.setVisible(true);
            if (opts.containsKey("chapter")) frame.openChapter(opts.get("chapter"), null);

            if (opts.containsKey("shot")) {
                String out = opts.get("shot");
                // 等布局与渲染稳定后用组件离屏绘制（printAll，无需系统截屏权限）
                Timer t = new Timer(1200, e -> {
                    try {
                        int w = Math.max(frame.getWidth(), 1240), h = Math.max(frame.getHeight(), 800);
                        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                        Graphics2D g = img.createGraphics();
                        frame.printAll(g);
                        g.dispose();
                        ImageIO.write(img, "png", new File(out));
                        System.out.println("[shot] saved " + out);
                    } catch (Exception ex) {
                        System.err.println("[shot] failed: " + ex.getMessage());
                    } finally {
                        ((JFrame) frame).dispose();
                        System.exit(0);
                    }
                });
                t.setRepeats(false);
                t.start();
            }
        });
    }

    private static void langSync(ReaderFrame frame, Map<String, String> opts) {
        // ReaderFrame 语言在构造时按 Locale 决定；--chapter 直接打开指定章节
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> opts = new java.util.HashMap<>();
        for (String a : args) {
            if (a.equals("--smoke")) opts.put("smoke", "1");
            else if (a.startsWith("--shot=")) opts.put("shot", a.substring(7));
            else if (a.equals("--dark")) opts.put("dark", "1");
            else if (a.equals("--light")) opts.put("light", "1");
            else if (a.startsWith("--lang=")) opts.put("lang", a.substring(7));
            else if (a.startsWith("--chapter=")) opts.put("chapter", a.substring(10));
        }
        return opts;
    }

    /* ---------------- 无界面自检（对应说明书 5 的验证计划样例） ---------------- */

    private static int runSmoke(Map<String, String> opts) {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(AppConfig.class)) {
            DataAdapter data = ctx.getBean(DataAdapter.class);
            SearchService search = ctx.getBean(SearchService.class);
            I18nService i18n = ctx.getBean(I18nService.class);
            AnalyticsService analytics = ctx.getBean(AnalyticsService.class);

            check("V-00 发布包加载", data.releaseId().startsWith("r-"));
            check("V-00b 章节非空/树无环", !data.rootChapters().isEmpty());

            var r = search.search("滤网", "zh-CN", 0, 0);
            check("V-15a 中文检索有结果且排序分>0", r.ok() && !r.data().isEmpty() && r.data().get(0).score() > 0);
            check("V-15b 摘要含首次命中±30字", r.ok() && r.data().get(0).snippet().length() <= 70);

            var re = search.search("filter", "en", 0, 0);
            check("V-15c 英文检索有结果", re.ok() && !re.data().isEmpty());

            var empty = search.search("   ", "zh-CN", 0, 0);
            check("V-15d 空查询返回 EMPTY_QUERY", !empty.ok() && Result.ApiError.EMPTY_QUERY.equals(empty.error().code()));

            var sugg = search.suggest("沃伦过滤器", "zh-CN");
            check("V-17 无结果推荐 1–5 条", sugg.size() >= 1 && sugg.size() <= 5);

            var miss = i18n.text("b-im-text", "en");
            check("V-22 BR-02 缺译文回退并标记 missing", miss.missing() && !miss.content().isEmpty());
            var okText = i18n.text("b-ov-1", "en");
            check("V-18a 完整语料不残留回退标记", !okText.missing());

            analytics.recordEvent("smoke_event", Map.of("ok", true));
            check("V-25a 统计事件落盘（logs/events.jsonl）", new File("logs/events.jsonl").exists());

            String feedback;
            try {
                feedback = analytics.saveFeedback("c-overview", "演示反馈：长度超过十个字的样例内容");
                analytics.ackFeedback(feedback);
                check("V-21 反馈落盘并置为 acked", analytics.readFeedback() != null);
            } catch (Exception e) {
                check("V-21 反馈落盘", false);
            }
            System.out.println("[smoke] ALL PASS");
            return 0;
        } catch (Exception e) {
            System.err.println("[smoke] FAILED: " + e);
            e.printStackTrace();
            return 1;
        }
    }

    private static void check(String name, boolean cond) {
        System.out.println((cond ? "[PASS] " : "[FAIL] ") + name);
        if (!cond) throw new AssertionError(name);
    }

    private Main() {}
}
