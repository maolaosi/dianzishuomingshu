package com.group8.manual.ui;

import com.group8.manual.core.Result;
import com.group8.manual.data.DataAdapter;
import com.group8.manual.model.Models.Manual;
import com.group8.manual.service.ChapterService;
import com.group8.manual.service.ChapterService.ChapterView;
import com.group8.manual.service.I18nService;
import com.group8.manual.state.ReaderState;
import com.group8.manual.ui.EditorialKit.CenteredReadingHost;
import com.group8.manual.ui.EditorialKit.WashBlock;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * 增量1 主阅读界面（极简无框杂志风）：
 * 56px 无框顶栏（固定显示产品名称与型号 UR-01）+ 左侧无框目录树 + 820px 居中流式正文阅读区。
 */
public class ReaderFrame extends JFrame {

    private final DataAdapter data;
    private final ChapterService chapters;
    private final I18nService i18n;
    private final ReaderState state;
    private final ThemeManager theme;

    private TocPanel tocPanel;
    private JScrollPane contentScroll;
    private JPanel viewportSlot;
    private ContentRenderer.Rendered rendered;

    public ReaderFrame(DataAdapter data, ChapterService chapters, I18nService i18n,
                       ReaderState state, ThemeManager theme) {
        super(data.release().manual().productName() + " " + data.release().manual().model() + " — 产品电子说明书");
        this.data = data;
        this.chapters = chapters;
        this.i18n = i18n;
        this.state = state;
        this.theme = theme;

        state.releaseId(data.releaseId());
        state.lang("zh-CN");

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1280, 820);
        setLocationRelativeTo(null);

        rebuildShell();
        if (!data.rootChapters().isEmpty()) {
            openChapter(data.rootChapters().get(0).chapterId(), null);
        }
    }

    private Palette pal() { return Palette.of(theme.isDark()); }

    private void rebuildShell() {
        Palette p = pal();
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(p.canvas());

        root.add(buildHeader(p), BorderLayout.NORTH);

        tocPanel = new TocPanel(data, chapters, p, state.lang(), cid -> openChapter(cid, null));
        root.add(tocPanel, BorderLayout.WEST);

        viewportSlot = new JPanel(new BorderLayout());
        viewportSlot.setBackground(p.canvas());

        contentScroll = new JScrollPane(viewportSlot);
        contentScroll.setBorder(BorderFactory.createEmptyBorder());
        contentScroll.setViewportBorder(null);
        contentScroll.getViewport().setBackground(p.canvas());
        contentScroll.getVerticalScrollBar().setUnitIncrement(24);
        contentScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        root.add(contentScroll, BorderLayout.CENTER);

        setContentPane(root);
    }

    /** 56px 极简无框顶栏：底部仅 1px 极淡分隔线，固定展示产品名称与型号（UR-01） */
    private JPanel buildHeader(Palette p) {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(p.canvas());
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, p.hairline()),
                BorderFactory.createEmptyBorder(10, 18, 10, 24)));

        Manual m = data.release().manual();

        // 左侧：折叠目录幽灵图标 + 流线洁净波纹标志 + 品牌型号
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);

        JButton menuBtn = EditorialKit.ghostButton("", UiIcons.of(UiIcons.Kind.MENU, 18, p.muted()), p);
        menuBtn.setToolTipText("折叠 / 展开目录");
        menuBtn.addActionListener(e -> {
            tocPanel.setVisible(!tocPanel.isVisible());
            revalidate();
            repaint();
        });

        JLabel waveMark = new JLabel(UiIcons.of(UiIcons.Kind.BRAND_WAVE, 22, p.accent()));
        waveMark.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 2));

        JLabel brandName = new JLabel(m.productName());
        brandName.setForeground(p.ink());
        brandName.setFont(brandName.getFont().deriveFont(Font.BOLD, 15f));
        brandName.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        brandName.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { openChapter("c-overview", null); }
        });

        JLabel modelLabel = new JLabel("  " + m.model() + " 电子说明书");
        modelLabel.setForeground(p.muted());
        modelLabel.setFont(modelLabel.getFont().deriveFont(Font.PLAIN, 12.5f));
        modelLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));

        left.add(menuBtn);
        left.add(waveMark);
        left.add(brandName);
        left.add(modelLabel);
        header.add(left, BorderLayout.WEST);

        // 右侧：无框浅/深色切换 + 安静版本号
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        right.setOpaque(false);

        JButton themeBtn = EditorialKit.ghostButton(
                theme.isDark() ? "浅色" : "深色",
                UiIcons.of(theme.isDark() ? UiIcons.Kind.SUN : UiIcons.Kind.MOON, 15, p.muted()),
                p);
        themeBtn.addActionListener(e -> toggleTheme());

        JLabel ver = new JLabel(m.version() + " · 增量 1");
        ver.setForeground(p.faint());
        ver.setFont(ver.getFont().deriveFont(Font.PLAIN, 12f));
        ver.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 6));

        right.add(themeBtn);
        right.add(ver);
        header.add(right, BorderLayout.EAST);

        return header;
    }

    public void openChapter(String chapterId, String anchorBlockId) {
        int reqId = state.nextRequestId();
        Result<ChapterView> r = chapters.render(chapterId, state.lang(), reqId, state.currentRequestId());
        if (!r.ok()) return;

        state.chapterId(chapterId);
        tocPanel.setActiveChapter(chapterId);

        ContentRenderer renderer = new ContentRenderer(
                data, chapters, i18n, pal(), state.lang(),
                this::openChapter,
                this::scrollToBlock);
        rendered = renderer.render(r.data());

        CenteredReadingHost centered = new CenteredReadingHost(rendered.column(), 820, pal().canvas());
        viewportSlot.removeAll();
        viewportSlot.add(centered, BorderLayout.CENTER);
        viewportSlot.revalidate();
        viewportSlot.repaint();

        SwingUtilities.invokeLater(() -> {
            if (anchorBlockId != null) scrollToBlock(anchorBlockId);
            else contentScroll.getVerticalScrollBar().setValue(0);
        });
    }

    /** UR-02：从部件名称锚点滚动定位至目标说明段落并柔和闪烁高亮 */
    public void scrollToBlock(String blockId) {
        if (rendered == null) return;
        WashBlock target = rendered.blocksById().get(blockId);
        if (target == null) return;

        Rectangle bounds = SwingUtilities.convertRectangle(target.getParent(), target.getBounds(), viewportSlot);
        int targetY = Math.max(0, bounds.y - 28);
        contentScroll.getVerticalScrollBar().setValue(targetY);
        target.flash(pal().flashWash());
    }

    private void toggleTheme() {
        String curChapter = state.chapterId();
        theme.setDark(!theme.isDark());
        SwingUtilities.updateComponentTreeUI(this);
        rebuildShell();
        if (curChapter != null) openChapter(curChapter, null);
        revalidate();
        repaint();
    }
}
