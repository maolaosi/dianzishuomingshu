package com.group8.manual.ui;

import com.group8.manual.data.DataAdapter;
import com.group8.manual.model.Models.Chapter;
import com.group8.manual.service.ChapterService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * VitePress 风格极简无框目录侧栏：
 * 层级使用 1px 极淡竖向导引线连接，当前激活项仅用 3px 蓝色短竖条 + 字重色彩标示，绝不画整行选中方框。
 */
public class TocPanel extends JPanel {

    private final DataAdapter data;
    private final ChapterService chapters;
    private final Palette pal;
    private final String lang;
    private final Consumer<String> onSelect;
    private final List<NavRow> rows = new ArrayList<>();
    private String activeChapterId;

    public TocPanel(DataAdapter data, ChapterService chapters, Palette pal, String lang, Consumer<String> onSelect) {
        super(new BorderLayout());
        this.data = data;
        this.chapters = chapters;
        this.pal = pal;
        this.lang = lang;
        this.onSelect = onSelect;

        setBackground(pal.sidebar());
        setPreferredSize(new Dimension(238, 0));
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, pal.hairline()));

        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setOpaque(false);
        list.setBorder(BorderFactory.createEmptyBorder(22, 0, 16, 0));

        for (Chapter root : data.rootChapters()) {
            addChapterRecursive(list, root, 0);
        }
        list.add(Box.createVerticalGlue());
        add(list, BorderLayout.CENTER);

        JLabel foot = new JLabel("增量 2 · " + data.releaseId() + " · 离线就绪");
        foot.setForeground(pal.faint());
        foot.setFont(foot.getFont().deriveFont(Font.PLAIN, 11f));
        foot.setBorder(BorderFactory.createEmptyBorder(12, 28, 18, 16));
        add(foot, BorderLayout.SOUTH);
    }

    private void addChapterRecursive(JPanel container, Chapter ch, int level) {
        NavRow row = new NavRow(ch, chapters.title(ch, lang), level);
        rows.add(row);
        container.add(row);
        for (Chapter child : data.childrenOf(ch.chapterId())) {
            addChapterRecursive(container, child, level + 1);
        }
    }

    public void setActiveChapter(String chapterId) {
        this.activeChapterId = chapterId;
        for (NavRow r : rows) r.repaint();
    }

    private class NavRow extends JPanel {
        private final Chapter chapter;
        private final String title;
        private final int level;
        private boolean hover = false;

        NavRow(Chapter chapter, String title, int level) {
            this.chapter = chapter;
            this.title = title;
            this.level = level;
            setOpaque(false);
            setAlignmentX(Component.LEFT_ALIGNMENT);
            int rowH = level == 0 ? 38 : 32;
            setPreferredSize(new Dimension(236, rowH));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, rowH));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                @Override public void mouseClicked(MouseEvent e) { onSelect.accept(chapter.chapterId()); }
            });
        }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            boolean active = chapter.chapterId().equals(activeChapterId);
            int h = getHeight();

            // 子层级左侧连续极淡竖向导引线
            if (level > 0) {
                g.setColor(pal.hairline());
                g.fillRect(30, 0, 1, h);
            }

            // 激活态仅画 3px 蓝色短竖条（不画任何背景框！）
            if (active) {
                g.setColor(pal.accent());
                int barX = level > 0 ? 29 : 17;
                g.fillRoundRect(barX, (h - 16) / 2, 3, 16, 3, 3);
            }

            int textX = 28 + level * 16;
            float fontSize = level == 0 ? 13.5f : 12.5f;
            int style = (active || level == 0) ? Font.BOLD : Font.PLAIN;
            g.setFont(getFont().deriveFont(style, fontSize));

            if (active) g.setColor(pal.accent());
            else if (hover) g.setColor(pal.ink());
            else g.setColor(level == 0 ? pal.ink() : pal.muted());

            int baseline = (h + g.getFontMetrics().getAscent() - g.getFontMetrics().getDescent()) / 2;
            g.drawString(title, textX, baseline);
            g.dispose();
        }
    }
}
