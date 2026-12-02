package com.group8.manual.ui;

import com.group8.manual.data.DataAdapter;
import com.group8.manual.model.Models.Block;
import com.group8.manual.model.Models.Chapter;
import com.group8.manual.model.Models.Param;
import com.group8.manual.service.AnalyticsService;
import com.group8.manual.service.I18nService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.GradientPaint;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 内容渲染器（说明书 3.8 布局 / M1、M2 构件）：
 * 章头、技术参数卡、指引入口卡、警示条、步骤卡、图片/视频/动画、FAQ 手风琴。
 * build() 返回渲染上下文：blockId → 组件映射（搜索定位）、媒体停驻回调（切章暂停）。
 */
public class ContentRenderer {

    public record Rendered(JPanel panel, Map<String, JComponent> blocksById,
                           List<Runnable> disposers, JComponent firstFocusTarget) {}

    private final DataAdapter data;
    private final I18nService i18n;
    private final AnalyticsService analytics;
    private final Palette pal;
    private final String lang;
    private final Consumer<String> onNavigate;   // 热点/引用跳转
    private final Runnable onOpenGuide;
    private final Runnable onRelayout;

    public ContentRenderer(DataAdapter data, I18nService i18n, AnalyticsService analytics,
                           Palette pal, String lang, Consumer<String> onNavigate,
                           Runnable onOpenGuide, Runnable onRelayout) {
        this.data = data;
        this.i18n = i18n;
        this.analytics = analytics;
        this.pal = pal;
        this.lang = lang;
        this.onNavigate = onNavigate;
        this.onOpenGuide = onOpenGuide;
        this.onRelayout = onRelayout;
    }

    public Rendered render(com.group8.manual.service.ChapterService.ChapterView view) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.PAGE_AXIS));
        panel.setBackground(pal.bg());
        panel.setBorder(BorderFactory.createEmptyBorder(18, 26, 30, 26));

        Map<String, JComponent> blocksById = new LinkedHashMap<>();
        List<Runnable> disposers = new ArrayList<>();

        /* 章头 */
        JLabel h1 = new JLabel(view.title());
        h1.setFont(h1.getFont().deriveFont(Font.BOLD, 26f));
        h1.setForeground(pal.text());
        h1.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(h1);
        if ("c-overview".equals(view.chapter().chapterId())) {
            var m = data.release().manual();
            JLabel sub = new JLabel(m.purpose() + " · " + m.version());
            sub.setForeground(pal.muted());
            sub.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(Box.createVerticalStrut(4));
            panel.add(sub);
        }
        panel.add(sep());

        /* 概述章：技术参数（UR-01 参数≥8项） */
        if ("c-overview".equals(view.chapter().chapterId())) {
            panel.add(sectionTitle(i18n.ui("params", lang)));
            panel.add(Box.createVerticalStrut(8));
            panel.add(paramsGrid(data.release().manual().parameters()));
        }

        /* 安装章：分步指引入口（C11） */
        if ("c-install".equals(view.chapter().chapterId())) {
            panel.add(Box.createVerticalStrut(10));
            panel.add(guideEntry());
        }

        /* FAQ 答案块集合：由手风琴渲染，不作为正文段落 */
        List<String> answerIds = data.faqAnswerIdsOf(view.chapter().chapterId());

        List<Block> faqBlocks = new ArrayList<>();
        for (Block b : view.blocks()) {
            if (answerIds.contains(b.blockId())) continue;
            if ("faq".equals(b.type())) { faqBlocks.add(b); continue; }
            JComponent comp = renderBlock(b, disposers);
            if (comp != null) {
                comp.setAlignmentX(Component.LEFT_ALIGNMENT);
                blocksById.put(b.blockId(), comp);
                panel.add(comp);
            }
        }

        /* FAQ 分组手风琴（UR-16：分组展开收起） */
        if (!faqBlocks.isEmpty()) panel.add(faqSection(faqBlocks, blocksById));

        panel.add(Box.createVerticalGlue()); // 吸收容器多余高度，避免组件被拉伸
        /* 恢复展开状态（按条目 ID 保持） */
        return new Rendered(panel, blocksById, disposers, h1);
    }

    /* ---------- 构件 ---------- */

    private JComponent renderBlock(Block b, List<Runnable> disposers) {
        I18nService.TextResult t = i18n.text(b.blockId(), lang);
        return switch (b.type()) {
            case "text" -> b.warningLevel() != null
                    ? callout(b, t)
                    : paragraph(b.blockId(), t);
            case "step" -> stepCard(b, t);
            case "image" -> imageFigure(b);
            case "video" -> videoFigure(b, disposers);
            case "animation" -> animationFigure(b, disposers);
            default -> paragraph(b.blockId(), t);
        };
    }

    /** 三级警示条：图标 + 文字 + 左侧色条（不只依赖颜色，UR-03） */
    private JComponent callout(Block b, I18nService.TextResult t) {
        Color border, bg, head;
        String label, icon;
        switch (b.warningLevel()) {
            case "warning" -> { border = pal.warnBorder(); bg = pal.warnBg(); head = pal.warnText(); label = lang.startsWith("en") ? "WARNING" : "警告"; icon = "⛔"; }
            case "caution" -> { border = pal.cautionBorder(); bg = pal.cautionBg(); head = pal.cautionText(); label = lang.startsWith("en") ? "CAUTION" : "注意"; icon = "⚠"; }
            default -> { border = pal.noteBorder(); bg = pal.noteBg(); head = pal.noteText(); label = lang.startsWith("en") ? "NOTE" : "提示"; icon = "ℹ"; }
        }
        JPanel card = new JPanel(new BorderLayout(0, 6));
        card.setBackground(bg);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, border),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        JLabel headLabel = new JLabel(icon + "  " + label);
        headLabel.setForeground(head);
        headLabel.setFont(headLabel.getFont().deriveFont(Font.BOLD, 12.5f));
        card.add(headLabel, BorderLayout.NORTH);
        card.add(textArea(t.content()), BorderLayout.CENTER);
        if (t.missing()) card.add(missingTip(), BorderLayout.SOUTH);
        return wrap(card, 14);
    }

    /** 步骤卡：渐变编号徽章 + 文本 + 配图（UR-06 编号与实物顺序一致） */
    private JComponent stepCard(Block b, I18nService.TextResult t) {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.PAGE_AXIS));
        card.setBackground(pal.panel());
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(pal.border()),
                BorderFactory.createEmptyBorder(14, 18, 14, 18)));

        JPanel head = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 12, 0));
        head.setOpaque(false);
        head.setAlignmentX(Component.LEFT_ALIGNMENT);
        head.add(stepBadge(b.orderNo()));
        JLabel stepWord = new JLabel(i18n.ui("step", lang).toUpperCase());
        stepWord.setForeground(pal.brand());
        stepWord.setFont(stepWord.getFont().deriveFont(Font.BOLD, 11f));
        head.add(stepWord);
        card.add(head);

        JTextArea text = textArea(t.content());
        text.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(Box.createVerticalStrut(8));
        card.add(text);
        if (t.missing()) { card.add(Box.createVerticalStrut(6)); card.add(missingTip()); }
        if (b.mediaId() != null) {
            card.add(Box.createVerticalStrut(10));
            ImageView img = new ImageView(data, b.mediaId(), pal, onNavigate, () -> zoomDialog(b.mediaId()));
            img.setAlignmentX(Component.LEFT_ALIGNMENT);
            card.add(img);
        }
        return wrap(card, 14);
    }

    private JComponent imageFigure(Block b) {
        ImageView img = new ImageView(data, b.mediaId(), pal, onNavigate, () -> zoomDialog(b.mediaId()));
        img.setAlignmentX(Component.LEFT_ALIGNMENT);
        return wrap(img, 12);
    }

    private JComponent videoFigure(Block b, List<Runnable> disposers) {
        VideoCard video = new VideoCard(data, b.mediaId(), pal,
                i18n.ui("videoTip", lang), i18n.ui("videoDemo", lang), analytics,
                playing -> {});
        disposers.add(video::shutdown);
        video.setAlignmentX(Component.LEFT_ALIGNMENT);
        return wrap(video, 12);
    }

    private JComponent animationFigure(Block b, List<Runnable> disposers) {
        AnimationCard anim = new AnimationCard(data, b.mediaId(), pal, i18n.ui("animTip", lang));
        disposers.add(anim::shutdown);
        anim.setAlignmentX(Component.LEFT_ALIGNMENT);
        return wrap(anim, 12);
    }

    /** FAQ 手风琴：问题头 + 可展开答案，展开状态按 blockId 记录在 ReaderState */
    private JComponent faqSection(List<Block> faqBlocks, Map<String, JComponent> blocksById) {
        JPanel section = new JPanel();
        section.setLayout(new BoxLayout(section, BoxLayout.PAGE_AXIS));
        section.setOpaque(false);
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        section.add(Box.createVerticalStrut(18));
        section.add(sectionTitle("FAQ"));
        var topicDict = java.util.Map.of(
                "filter", lang.startsWith("en") ? "Filter" : "滤网",
                "noise", lang.startsWith("en") ? "Noise" : "噪音",
                "wifi", lang.startsWith("en") ? "Connectivity" : "连接");
        String lastTopic = null;
        for (Block f : faqBlocks) {
            if (!f.topic().equals(lastTopic)) {
                lastTopic = f.topic();
                JLabel topic = new JLabel(topicDict.getOrDefault(f.topic(), f.topic()).toUpperCase());
                topic.setForeground(pal.muted());
                topic.setFont(topic.getFont().deriveFont(Font.BOLD, 11f));
                topic.setAlignmentX(Component.LEFT_ALIGNMENT);
                section.add(Box.createVerticalStrut(10));
                section.add(topic);
            }
            I18nService.TextResult q = i18n.text(f.blockId(), lang);
            I18nService.TextResult a = i18n.text(f.answerBlockId(), lang);
            boolean open = com.group8.manual.ui.FaqRegistry.isOpen(f.blockId());

            JPanel item = new JPanel();
            item.setLayout(new BoxLayout(item, BoxLayout.PAGE_AXIS));
            item.setBackground(pal.panel());
            item.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(open ? pal.brand() : pal.border()),
                    BorderFactory.createEmptyBorder(2, 2, 2, 2)));

            JButton head = new JButton((open ? "▾  " : "▸  ") + q.content());
            head.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
            head.setFont(head.getFont().deriveFont(Font.BOLD, 13.5f));
            head.setForeground(pal.text());
            head.setBackground(pal.panel());
            head.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
            head.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            head.setAlignmentX(Component.LEFT_ALIGNMENT);
            head.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            item.add(head);

            JPanel answer = new JPanel(new java.awt.GridLayout(0, 1));
            answer.setBackground(pal.panel());
            if (a.missing()) answer.add(missingTip());
            JTextArea body = textArea(a.content());
            body.setFont(body.getFont().deriveFont(13.5f));
            body.setBorder(BorderFactory.createEmptyBorder(0, 14, 12, 14));
            answer.add(body);
            answer.setVisible(open);
            answer.setAlignmentX(Component.LEFT_ALIGNMENT);
            answer.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
            if (open) item.add(answer); // 折叠时不挂载，避免隐藏组件占位

            head.addActionListener(e -> {
                boolean nowOpen = (answer.getParent() == null);
                head.setText((nowOpen ? "▾  " : "▸  ") + q.content());
                item.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(nowOpen ? pal.brand() : pal.border()),
                        BorderFactory.createEmptyBorder(2, 2, 2, 2)));
                if (nowOpen) item.add(answer, 1); else item.remove(answer);
                item.setMaximumSize(new Dimension(Integer.MAX_VALUE, item.getPreferredSize().height));
                com.group8.manual.ui.FaqRegistry.setOpen(f.blockId(), nowOpen);
                onRelayout.run();
            });
            item.setAlignmentX(Component.LEFT_ALIGNMENT);
            item.setMaximumSize(new Dimension(Integer.MAX_VALUE, item.getPreferredSize().height));
            blocksById.put(f.blockId(), item);
            section.add(Box.createVerticalStrut(6));
            section.add(item);
        }
        return section;
    }

    /* ---------- 通用件 ---------- */

    private JComponent paragraph(String blockId, I18nService.TextResult t) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.PAGE_AXIS));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (t.missing()) { p.add(missingTip()); p.add(Box.createVerticalStrut(4)); }
        JTextArea text = textArea(t.content());
        text.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(text);
        return wrap(p, 12);
    }

    private JComponent paramsGrid(List<Param> params) {
        JPanel grid = new JPanel(new GridLayout(0, 2, 0, 0));
        grid.setBackground(pal.panel());
        grid.setBorder(BorderFactory.createLineBorder(pal.border()));
        grid.setAlignmentX(Component.LEFT_ALIGNMENT);
        int i = 0;
        for (Param p : params) {
            JPanel cell = new JPanel(new BorderLayout());
            cell.setBackground(i++ % 2 == 0 ? pal.panel() : pal.panelAlt());
            cell.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
            JLabel name = new JLabel(p.name());
            name.setForeground(pal.muted());
            JLabel value = new JLabel(p.value());
            value.setForeground(pal.text());
            value.setFont(value.getFont().deriveFont(Font.BOLD, 12.5f));
            cell.add(name, BorderLayout.WEST);
            cell.add(value, BorderLayout.EAST);
            grid.add(cell);
        }
        return wrap(grid, 10);
    }

    private JComponent guideEntry() {
        JPanel card = new JPanel(new BorderLayout(14, 0));
        card.setBackground(pal.brandSoft());
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(pal.brand()),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        JLabel text = new JLabel("<html><b>" + i18n.ui("guide", lang) + "</b><br>" +
                "<font color='#" + Integer.toHexString(pal.muted().getRGB()).substring(2) + "'>" +
                esc(i18n.text("b-ig-text", lang).content()) + "</font></html>");
        JButton start = new JButton(i18n.ui("guideStart", lang));
        start.addActionListener(e -> onOpenGuide.run());
        card.add(text, BorderLayout.CENTER);
        card.add(start, BorderLayout.EAST);
        return wrap(card, 14);
    }

    /** 渐变圆形编号徽章 */
    private JComponent stepBadge(int n) {
        return new JComponent() {
            { setPreferredSize(new Dimension(30, 30)); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0;
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setPaint(new GradientPaint(0, 0, pal.brand(), getWidth(), getHeight(), pal.brandDark()));
                g.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
                g.setColor(Color.WHITE);
                g.setFont(g.getFont().deriveFont(Font.BOLD, 13f));
                Font fm = g.getFont();
                int w = g.getFontMetrics(fm).stringWidth(String.valueOf(n));
                g.drawString(String.valueOf(n), (getWidth() - w) / 2f, getHeight() / 2f + 5);
            }
        };
    }

    private JTextArea textArea(String content) {
        JTextArea ta = new JTextArea(content);
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        ta.setEditable(false);
        ta.setFocusable(false);
        ta.setOpaque(false);
        ta.setFont(ta.getFont().deriveFont(15f));
        ta.setForeground(pal.text());
        return ta;
    }

    private JComponent missingTip() {
        JLabel tip = new JLabel("⚠ " + i18n.ui("missingTranslation", lang));
        tip.setOpaque(true);
        tip.setBackground(pal.cautionBg());
        tip.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(pal.cautionBorder()),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)));
        tip.setForeground(pal.cautionText());
        tip.setFont(tip.getFont().deriveFont(Font.PLAIN, 12f));
        return tip;
    }

    private JComponent sep() {
        JPanel s = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(pal.border());
                g.fillRect(0, getHeight() / 2 - 1, getWidth(), 1);
            }
        };
        s.setMaximumSize(new Dimension(Integer.MAX_VALUE, 2));
        s.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel holder = new JPanel(new java.awt.GridLayout(1, 1));
        holder.setOpaque(false);
        holder.add(s);
        holder.setMaximumSize(new Dimension(Integer.MAX_VALUE, 2));
        holder.setAlignmentX(Component.LEFT_ALIGNMENT);
        JComponent outer = wrap(holder, 0);
        outer.setMaximumSize(new Dimension(Integer.MAX_VALUE, 2));
        return outer;
    }

    private JLabel sectionTitle(String text) {
        JLabel l = new JLabel("▍" + text);
        l.setForeground(pal.text());
        l.setFont(l.getFont().deriveFont(Font.BOLD, 17f));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    /** 卡片统一外边距 */
    private JComponent wrap(JComponent inner, int margin) {
        JPanel holder = new JPanel(new java.awt.GridLayout(1, 1));
        holder.setOpaque(false);
        holder.add(inner);
        holder.setBorder(BorderFactory.createEmptyBorder(0, 0, margin, 0));
        holder.setAlignmentX(Component.LEFT_ALIGNMENT);
        holder.setMaximumSize(new Dimension(Integer.MAX_VALUE, holder.getPreferredSize().height));
        return holder;
    }

    private String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;");
    }

    /** 图片放大模态层（C8：保留章标题，Esc/点击关闭） */
    private void zoomDialog(String mediaId) {
        Chapter ch = data.chapter(state()).orElse(null);
        String title = ch == null ? "" : titleOf(ch);
        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(onNavigateComponent()), title, java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(pal.darkScreen());
        ImageView big = new ImageView(data, mediaId, pal, null, null);
        big.setPreferredSize(new Dimension(880, 580));
        root.add(big, BorderLayout.CENTER);
        JLabel hint = new JLabel(i18n.ui("zoomTip", lang) + " · Esc 关闭", javax.swing.SwingConstants.CENTER);
        hint.setForeground(pal.darkScreenText());
        root.add(hint, BorderLayout.SOUTH);
        d.setContentPane(root);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                javax.swing.KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        big.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { d.dispose(); }
        });
        d.pack();
        d.setLocationRelativeTo(d.getOwner());
        d.setVisible(true);
    }

    /* 挂钩：由 ReaderFrame 注入当前章节与标题逻辑，避免双向依赖 */
    private static final java.util.function.Supplier<String> STATE = () -> null;
    private java.util.function.Supplier<String> stateSupplier = STATE;
    private java.util.function.Supplier<String> titleSupplier = () -> null;
    private Component navigateAnchor;

    public void hooks(java.util.function.Supplier<String> state, java.util.function.Supplier<String> title, Component anchor) {
        this.stateSupplier = state;
        this.titleSupplier = title;
        this.navigateAnchor = anchor;
    }

    private String state() { return stateSupplier.get(); }
    private String titleOf(Chapter ch) { return titleSupplier.get(); }
    private Component onNavigateComponent() { return navigateAnchor; }
}
