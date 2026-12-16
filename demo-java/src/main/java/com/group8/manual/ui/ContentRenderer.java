package com.group8.manual.ui;

import com.group8.manual.data.DataAdapter;
import com.group8.manual.model.Models.Block;
import com.group8.manual.model.Models.Highlight;
import com.group8.manual.model.Models.Manual;
import com.group8.manual.model.Models.Param;
import com.group8.manual.service.ChapterService;
import com.group8.manual.service.ChapterService.ChapterView;
import com.group8.manual.service.ChapterService.Crumb;
import com.group8.manual.service.I18nService;
import com.group8.manual.service.I18nService.TextView;
import com.group8.manual.ui.EditorialKit.EditorialText;
import com.group8.manual.ui.EditorialKit.WashBlock;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * 增量1 无框杂志风正文渲染器（覆盖 UR-01 ~ UR-04）：
 * - 零外框参数表（仅保留行间 1px 极淡横线）
 * - 无框部件索引与三要素（位置 / 作用 / 提示）流式条目，支持锚点跳转柔和闪烁高亮
 * - 零描边三级安全警示色带（警告置顶 + 矢量图标 + 左侧 3px 色条）
 * - 连续细时间轴文字操作步骤与要点圆点列表
 */
public class ContentRenderer {

    public record Rendered(JPanel column, Map<String, WashBlock> blocksById) {}

    private final DataAdapter data;
    private final ChapterService chapters;
    private final I18nService i18n;
    private final Palette pal;
    private final String lang;
    private final BiConsumer<String, String> onNavigateChapter;
    private final Consumer<String> onAnchorScroll;
    private boolean multiCard;

    public ContentRenderer(DataAdapter data, ChapterService chapters, I18nService i18n,
                           Palette pal, String lang,
                           BiConsumer<String, String> onNavigateChapter,
                           Consumer<String> onAnchorScroll) {
        this.data = data;
        this.chapters = chapters;
        this.i18n = i18n;
        this.pal = pal;
        this.lang = lang;
        this.onNavigateChapter = onNavigateChapter;
        this.onAnchorScroll = onAnchorScroll;
    }

    public Rendered render(ChapterView view) {
        JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setOpaque(false);
        col.setBorder(BorderFactory.createEmptyBorder(34, 0, 56, 0));

        Map<String, WashBlock> blocksById = new LinkedHashMap<>();
        String cid = view.chapter().chapterId();

        // 1. 顶部极简眉标 / 可点击返回上级面包屑（零边框）
        col.add(buildEyebrowBreadcrumb(cid));
        col.add(Box.createVerticalStrut(10));

        // 2. 首页（c-overview）采用无框杂志 Hero + 10项细线规格表（UR-01）
        if ("c-overview".equals(cid)) {
            col.add(buildOverviewHero(data.release().manual()));
            col.add(Box.createVerticalStrut(30));
            col.add(EditorialKit.hairline(pal.hairline()));
            col.add(Box.createVerticalStrut(28));
            col.add(buildBorderlessSpecs(data.release().manual().parameters()));
            col.add(Box.createVerticalStrut(32));
            col.add(EditorialKit.hairline(pal.hairline()));
            col.add(Box.createVerticalStrut(28));
        } else {
            JLabel h1 = new JLabel(view.title());
            h1.setFont(h1.getFont().deriveFont(Font.BOLD, 28f));
            h1.setForeground(pal.ink());
            h1.setAlignmentX(Component.LEFT_ALIGNMENT);
            col.add(h1);
            col.add(Box.createVerticalStrut(20));
        }

        // 3. 若本章包含部件条目（UR-02），在顶部生成无框快速索引锚点栏
        List<Block> partBlocks = view.blocks().stream().filter(b -> "part".equals(b.type())).toList();
        if (!partBlocks.isEmpty()) {
            col.add(buildPartQuickIndex(partBlocks));
            col.add(Box.createVerticalStrut(22));
            col.add(EditorialKit.hairline(pal.hairline()));
            col.add(Box.createVerticalStrut(18));
        }

        // 4. 逐块流式渲染正文
        List<Block> blocks = view.blocks();
        multiCard = blocks.stream().filter(x -> "func_card".equals(x.type())).count() > 1;
        for (int i = 0; i < blocks.size(); i++) {
            Block b = blocks.get(i);
            boolean isLastStep = "step_text".equals(b.type())
                    && (i == blocks.size() - 1 || !"step_text".equals(blocks.get(i + 1).type()));
            WashBlock renderedBlock = renderBlock(b, isLastStep);
            if (renderedBlock != null) {
                renderedBlock.setAlignmentX(Component.LEFT_ALIGNMENT);
                blocksById.put(b.blockId(), renderedBlock);
                col.add(renderedBlock);
            }
        }

        return new Rendered(col, blocksById);
    }

    private JComponent buildEyebrowBreadcrumb(String chapterId) {
        List<Crumb> chain = chapters.breadcrumbs(chapterId, lang);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bar.setOpaque(false);
        bar.setAlignmentX(Component.LEFT_ALIGNMENT);

        if (chain.size() <= 1) {
            Manual m = data.release().manual();
            JLabel eyebrow = new JLabel("CLOUDPURE " + m.model() + "  ·  " + (chain.isEmpty() ? "" : chain.get(0).title()) + "   ");
            eyebrow.setForeground(pal.accent());
            eyebrow.setFont(eyebrow.getFont().deriveFont(Font.BOLD, 11.5f));
            bar.add(eyebrow);
        } else {
            for (int i = 0; i < chain.size(); i++) {
                Crumb c = chain.get(i);
                if (i < chain.size() - 1) {
                    JLabel link = new JLabel(c.title());
                    link.setForeground(pal.muted());
                    link.setFont(link.getFont().deriveFont(Font.PLAIN, 12.5f));
                    link.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
                    link.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                    link.addMouseListener(new MouseAdapter() {
                        @Override public void mouseEntered(MouseEvent e) { link.setForeground(pal.accent()); }
                        @Override public void mouseExited(MouseEvent e) { link.setForeground(pal.muted()); }
                        @Override public void mouseClicked(MouseEvent e) { onNavigateChapter.accept(c.chapterId(), null); }
                    });
                    bar.add(link);
                    JLabel sep = new JLabel("  /  ");
                    sep.setForeground(pal.faint());
                    sep.setFont(sep.getFont().deriveFont(Font.PLAIN, 12f));
                    sep.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 4));
                    bar.add(sep);
                } else {
                    JLabel cur = new JLabel(c.title());
                    cur.setForeground(pal.ink());
                    cur.setFont(cur.getFont().deriveFont(Font.BOLD, 12.5f));
                    cur.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));
                    bar.add(cur);
                }
            }
        }
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        return bar;
    }

    /** 首页无框杂志风 Hero 区：大字标题 + 1.6倍行距用途说明 + 无框竖线核心指标 + 单点主按钮 */
    private JComponent buildOverviewHero(Manual m) {
        JPanel hero = new JPanel();
        hero.setLayout(new BoxLayout(hero, BoxLayout.Y_AXIS));
        hero.setOpaque(false);
        hero.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        titleRow.setOpaque(false);
        titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel title = new JLabel(m.productName());
        title.setFont(title.getFont().deriveFont(Font.BOLD, 31f));
        title.setForeground(pal.ink());
        JLabel modelTag = new JLabel("   " + m.model() + " · " + m.version());
        modelTag.setFont(modelTag.getFont().deriveFont(Font.PLAIN, 16f));
        modelTag.setForeground(pal.muted());
        titleRow.add(title);
        titleRow.add(modelTag);
        titleRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        hero.add(titleRow);
        hero.add(Box.createVerticalStrut(14));

        EditorialText lead = new EditorialText(m.purpose(), 15.5f, pal.body(), 740);
        lead.setAlignmentX(Component.LEFT_ALIGNMENT);
        hero.add(lead);

        if (m.highlights() != null && !m.highlights().isEmpty()) {
            hero.add(Box.createVerticalStrut(24));
            JPanel metrics = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            metrics.setOpaque(false);
            metrics.setAlignmentX(Component.LEFT_ALIGNMENT);

            for (int i = 0; i < m.highlights().size(); i++) {
                Highlight hl = m.highlights().get(i);
                JPanel item = new JPanel();
                item.setLayout(new BoxLayout(item, BoxLayout.Y_AXIS));
                item.setOpaque(false);
                if (i > 0) {
                    item.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createMatteBorder(0, 1, 0, 0, pal.hairlineStrong()),
                            BorderFactory.createEmptyBorder(0, 28, 0, 34)));
                } else {
                    item.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 34));
                }
                JLabel val = new JLabel(hl.value());
                val.setFont(val.getFont().deriveFont(Font.BOLD, 23f));
                val.setForeground(pal.accent());
                JLabel lbl = new JLabel(hl.label());
                lbl.setFont(lbl.getFont().deriveFont(Font.PLAIN, 12f));
                lbl.setForeground(pal.muted());
                item.add(val);
                item.add(Box.createVerticalStrut(3));
                item.add(lbl);
                metrics.add(item);
            }
            metrics.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
            hero.add(metrics);
        }

        hero.add(Box.createVerticalStrut(26));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton primary = EditorialKit.primaryPill(
                i18n.ui("jumpParts", lang),
                UiIcons.of(UiIcons.Kind.ARROW_RIGHT, 15, pal.ctaFg()),
                pal);
        primary.addActionListener(e -> onNavigateChapter.accept("c-parts", null));

        JButton secondary = EditorialKit.inlineLink(i18n.ui("jumpSafety", lang), pal);
        secondary.setBorder(BorderFactory.createEmptyBorder(8, 22, 8, 8));
        secondary.addActionListener(e -> onNavigateChapter.accept("c-safety", null));

        actions.add(primary);
        actions.add(secondary);
        actions.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        hero.add(actions);

        return hero;
    }

    /** Apple 硬件规格页风格：双列纯文字 + 行间 1px 极淡底线，零外边框、零竖向格子线（UR-01） */
    private JComponent buildBorderlessSpecs(List<Param> params) {
        JPanel sec = new JPanel();
        sec.setLayout(new BoxLayout(sec, BoxLayout.Y_AXIS));
        sec.setOpaque(false);
        sec.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        head.setOpaque(false);
        head.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel h2 = new JLabel(i18n.ui("paramsTitle", lang));
        h2.setFont(h2.getFont().deriveFont(Font.BOLD, 18.5f));
        h2.setForeground(pal.ink());
        JLabel sub = new JLabel("   " + i18n.ui("paramsSub", lang));
        sub.setFont(sub.getFont().deriveFont(Font.PLAIN, 12.5f));
        sub.setForeground(pal.faint());
        sub.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));
        head.add(h2);
        head.add(sub);
        head.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        sec.add(head);
        sec.add(Box.createVerticalStrut(14));

        JPanel grid = new JPanel(new GridLayout(0, 2, 56, 0));
        grid.setOpaque(false);
        grid.setAlignmentX(Component.LEFT_ALIGNMENT);

        for (Param p : params) {
            JPanel row = new JPanel(new BorderLayout(12, 0));
            row.setOpaque(false);
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, pal.hairline()),
                    BorderFactory.createEmptyBorder(11, 0, 11, 0)));
            JLabel k = new JLabel(p.name());
            k.setForeground(pal.muted());
            k.setFont(k.getFont().deriveFont(Font.PLAIN, 13f));
            JLabel v = new JLabel(p.value());
            v.setForeground(pal.ink());
            v.setFont(v.getFont().deriveFont(Font.BOLD, 13f));
            row.add(k, BorderLayout.WEST);
            row.add(v, BorderLayout.EAST);
            grid.add(row);
        }
        grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, ((params.size() + 1) / 2) * 44));
        sec.add(grid);
        return sec;
    }

    /** 部件名称快速锚点栏（UR-02：点击部件名称直达对应说明段落并柔和闪烁高亮，零外框） */
    private JComponent buildPartQuickIndex(List<Block> partBlocks) {
        JPanel wrap = new JPanel();
        wrap.setLayout(new BoxLayout(wrap, BoxLayout.Y_AXIS));
        wrap.setOpaque(false);
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel tip = new JLabel(i18n.ui("quickAnchor", lang));
        tip.setForeground(pal.faint());
        tip.setFont(tip.getFont().deriveFont(Font.BOLD, 11.5f));
        tip.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));
        tip.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrap.add(tip);
        wrap.add(Box.createVerticalStrut(10));

        JPanel links = new JPanel(new GridLayout(0, 3, 14, 4));
        links.setOpaque(false);
        links.setAlignmentX(Component.LEFT_ALIGNMENT);

        for (int i = 0; i < partBlocks.size(); i++) {
            Block b = partBlocks.get(i);
            TextView tv = i18n.text(b.blockId(), lang);
            String num = String.format("%02d  ", b.partIndex() == null ? (i + 1) : b.partIndex());
            JButton btn = EditorialKit.ghostButton(num + tv.title(), null, pal);
            btn.setHorizontalAlignment(JButton.LEFT);
            btn.setForeground(pal.accent());
            btn.setFont(btn.getFont().deriveFont(Font.BOLD, 12.5f));
            btn.setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 8));
            btn.addActionListener(e -> onAnchorScroll.accept(b.blockId()));
            links.add(btn);
        }
        int rows = (partBlocks.size() + 2) / 3;
        links.setMaximumSize(new Dimension(Integer.MAX_VALUE, rows * 32));
        wrap.add(links);
        return wrap;
    }

    private WashBlock renderBlock(Block b, boolean isLastStep) {
        TextView tv = i18n.text(b.blockId(), lang);
        if (b.warningLevel() != null) {
            return buildCallout(b, tv);
        }
        return switch (b.type()) {
            case "func_card" -> new FunctionCard(b.frames() == null ? List.of() : b.frames(), tv, pal, multiCard);
            case "part" -> buildPartItem(b, tv);
            case "list" -> buildBulletList(tv);
            case "step_text" -> buildTimelineStep(b, tv, isLastStep);
            default -> buildParagraph(tv);
        };
    }

    /** 普通正文段落（1.6 倍行距，无框） */
    private WashBlock buildParagraph(TextView tv) {
        WashBlock wrap = new WashBlock(new BorderLayout(), null, null, 10);
        wrap.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));
        wrap.add(new EditorialText(tv.content(), 15f, pal.body(), 760), BorderLayout.CENTER);
        return wrap;
    }

    /** UR-02 部件说明条目：编号 + 标题 + 位置/作用/操作提示三行纯文字流，仅底部 1px 极淡分隔线 */
    private WashBlock buildPartItem(Block b, TextView tv) {
        WashBlock item = new WashBlock(new BorderLayout(0, 10), null, null, 12);
        item.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, pal.hairline()),
                BorderFactory.createEmptyBorder(18, 8, 20, 8)));

        JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        head.setOpaque(false);
        String idx = String.format("%02d", b.partIndex() == null ? b.orderNo() : b.partIndex());
        JLabel num = new JLabel(idx + "   ");
        num.setForeground(pal.accent());
        num.setFont(num.getFont().deriveFont(Font.BOLD, 15f));
        JLabel title = new JLabel(tv.title());
        title.setForeground(pal.ink());
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16.5f));
        head.add(num);
        head.add(title);
        item.add(head, BorderLayout.NORTH);

        JPanel fields = new JPanel();
        fields.setLayout(new BoxLayout(fields, BoxLayout.Y_AXIS));
        fields.setOpaque(false);
        fields.setBorder(BorderFactory.createEmptyBorder(2, 32, 0, 0));
        fields.add(partMetaRow(i18n.ui("posLabel", lang), tv.position()));
        fields.add(Box.createVerticalStrut(6));
        fields.add(partMetaRow(i18n.ui("roleLabel", lang), tv.role()));
        fields.add(Box.createVerticalStrut(6));
        fields.add(partMetaRow(i18n.ui("tipLabel", lang), tv.tip()));

        item.add(fields, BorderLayout.CENTER);
        return item;
    }

    private JComponent partMetaRow(String label, String text) {
        JPanel row = new JPanel(new BorderLayout(14, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel k = new JLabel(label);
        k.setForeground(pal.faint());
        k.setFont(k.getFont().deriveFont(Font.BOLD, 12.5f));
        k.setPreferredSize(new Dimension(62, 22));
        k.setVerticalAlignment(JLabel.TOP);
        k.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
        row.add(k, BorderLayout.WEST);
        row.add(new EditorialText(text, 14f, pal.body(), 650), BorderLayout.CENTER);
        return row;
    }

    /** UR-04 要点圆点列表（无框） */
    private WashBlock buildBulletList(TextView tv) {
        WashBlock sec = new WashBlock(new BorderLayout(), null, null, 10);
        sec.setBorder(BorderFactory.createEmptyBorder(4, 0, 26, 0));

        JPanel inner = new JPanel();
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        inner.setOpaque(false);

        if (!tv.title().isBlank()) {
            JLabel h2 = new JLabel(tv.title());
            h2.setFont(h2.getFont().deriveFont(Font.BOLD, 18f));
            h2.setForeground(pal.ink());
            h2.setAlignmentX(Component.LEFT_ALIGNMENT);
            inner.add(h2);
            inner.add(Box.createVerticalStrut(10));
        }
        if (!tv.content().isBlank()) {
            EditorialText lead = new EditorialText(tv.content(), 14.5f, pal.muted(), 740);
            lead.setAlignmentX(Component.LEFT_ALIGNMENT);
            inner.add(lead);
            inner.add(Box.createVerticalStrut(12));
        }
        for (String bullet : tv.bullets()) {
            JPanel li = new JPanel(new BorderLayout(12, 0));
            li.setOpaque(false);
            li.setAlignmentX(Component.LEFT_ALIGNMENT);
            li.setBorder(BorderFactory.createEmptyBorder(4, 4, 6, 0));
            JComponent dot = new JComponent() {
                { setPreferredSize(new Dimension(10, 22)); }
                @Override protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0;
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setColor(pal.accent());
                    g.fillOval(2, 9, 5, 5);
                }
            };
            li.add(dot, BorderLayout.WEST);
            li.add(new EditorialText(bullet, 14.5f, pal.body(), 720), BorderLayout.CENTER);
            inner.add(li);
        }
        sec.add(inner, BorderLayout.CENTER);
        return sec;
    }

    /** 左侧连续细时间轴文字步骤（无卡片外框；后续增量2可直接在此并排挂载配图） */
    private WashBlock buildTimelineStep(Block b, TextView tv, boolean isLast) {
        WashBlock row = new WashBlock(new BorderLayout(18, 0), null, null, 10);

        JComponent rail = new JComponent() {
            { setPreferredSize(new Dimension(34, 48)); }
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int cx = 16;
                if (!isLast) {
                    g.setColor(pal.hairlineStrong());
                    g.setStroke(new BasicStroke(1.5f));
                    g.drawLine(cx, 28, cx, getHeight());
                }
                g.setColor(pal.accent());
                g.fillOval(cx - 13, 2, 26, 26);
                g.setColor(java.awt.Color.WHITE);
                g.setFont(getFont().deriveFont(Font.BOLD, 12.5f));
                String s = String.valueOf(b.orderNo());
                int sw = g.getFontMetrics().stringWidth(s);
                g.drawString(s, cx - sw / 2, 20);
                g.dispose();
            }
        };

        JPanel textCol = new JPanel();
        textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));
        textCol.setOpaque(false);
        textCol.setBorder(BorderFactory.createEmptyBorder(3, 0, isLast ? 12 : 28, 0));

        JLabel title = new JLabel(tv.title());
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
        title.setForeground(pal.ink());
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        textCol.add(title);
        textCol.add(Box.createVerticalStrut(6));

        EditorialText body = new EditorialText(tv.content(), 14.5f, pal.body(), 700);
        body.setAlignmentX(Component.LEFT_ALIGNMENT);
        textCol.add(body);

        row.add(rail, BorderLayout.WEST);
        row.add(textCol, BorderLayout.CENTER);
        return row;
    }

    /** UR-03 三级安全注意事项：无外框柔和底晕 + 左侧 3px 色条 + 矢量警示图标 */
    private WashBlock buildCallout(Block b, TextView tv) {
        java.awt.Color bg, bar, ink;
        String levelText;
        UiIcons.Kind iconKind;
        switch (b.warningLevel()) {
            case "warning" -> {
                bg = pal.warnBg(); bar = pal.warnBar(); ink = pal.warnInk();
                levelText = "警告 WARNING"; iconKind = UiIcons.Kind.WARNING;
            }
            case "caution" -> {
                bg = pal.cautionBg(); bar = pal.cautionBar(); ink = pal.cautionInk();
                levelText = "注意 CAUTION"; iconKind = UiIcons.Kind.CAUTION;
            }
            default -> {
                bg = pal.noteBg(); bar = pal.noteBar(); ink = pal.noteInk();
                levelText = "提示 NOTE"; iconKind = UiIcons.Kind.INFO;
            }
        }

        WashBlock outer = new WashBlock(new BorderLayout(), null, null, 0);
        outer.setBorder(BorderFactory.createEmptyBorder(0, 0, 16, 0));

        WashBlock strip = new WashBlock(new BorderLayout(0, 8), bg, bar, 10);
        strip.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));

        String headStr = tv.title().isBlank() ? levelText : (levelText + "  ·  " + tv.title());
        JLabel head = new JLabel(headStr, UiIcons.of(iconKind, 16, ink), JLabel.LEFT);
        head.setIconTextGap(8);
        head.setForeground(ink);
        head.setFont(head.getFont().deriveFont(Font.BOLD, 13f));
        strip.add(head, BorderLayout.NORTH);
        strip.add(new EditorialText(tv.content(), 14f, pal.body(), 710), BorderLayout.CENTER);

        outer.add(strip, BorderLayout.CENTER);
        return outer;
    }
}
