package com.group8.manual.ui;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextPane;
import javax.swing.Scrollable;
import javax.swing.Timer;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.text.View;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * 极简无框杂志风组件库：
 * 1. GhostButton：平时无任何边框与底色，仅悬停浮现柔和圆角底晕
 * 2. PrimaryPill：克制的单点实心胶囊行动按钮
 * 3. SoftWashBlock：无描边色带（用于三级安全警示与锚点闪烁高亮）
 * 4. EditorialText：真实 1.6 倍舒适行距富文本（满足 UR-04 ≥ 1.5 倍行距）
 * 5. CenteredReadingHost：820px 最大可读宽度居中流式画布（满足设计书 3.8.1）
 */
public final class EditorialKit {

    public static final float LINE_SPACING_EXTRA = 0.58f; // 约 1.60 倍行距（UR-04）

    private EditorialKit() {}

    /** 无框幽灵按钮（零描边！） */
    public static JButton ghostButton(String text, Icon icon, Palette pal) {
        JButton b = new JButton(text, icon) {
            private boolean hover = false;
            {
                addMouseListener(new MouseAdapter() {
                    @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                    @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                });
            }

            @Override protected void paintComponent(Graphics g0) {
                if (hover) {
                    Graphics2D g = (Graphics2D) g0.create();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setColor(pal.subtleWash());
                    g.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                    g.dispose();
                }
                super.paintComponent(g0);
            }
        };
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setForeground(pal.muted());
        b.setFont(b.getFont().deriveFont(Font.PLAIN, 12.5f));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        int hPad = (text == null || text.isEmpty()) ? 7 : 10;
        b.setBorder(BorderFactory.createEmptyBorder(6, hPad, 6, hPad));
        return b;
    }

    /** 实心胶囊主行动按钮（无描边） */
    public static JButton primaryPill(String text, Icon rightIcon, Palette pal) {
        JButton b = new JButton(text, rightIcon) {
            private boolean hover = false;
            {
                addMouseListener(new MouseAdapter() {
                    @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                    @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                });
            }

            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(hover ? pal.accent() : pal.ctaBg());
                g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g.dispose();
                setForeground(hover ? Color.WHITE : pal.ctaFg());
                super.paintComponent(g0);
            }
        };
        if (rightIcon != null) {
            b.setHorizontalTextPosition(JButton.LEFT);
            b.setIconTextGap(8);
        }
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setForeground(pal.ctaFg());
        b.setFont(b.getFont().deriveFont(Font.BOLD, 12.5f));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(9, 20, 9, 20));
        return b;
    }

    /** 纯文字内联链接按钮（零背景、零边框） */
    public static JButton inlineLink(String text, Palette pal) {
        JButton b = new JButton(text);
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setForeground(pal.accent());
        b.setFont(b.getFont().deriveFont(Font.BOLD, 13f));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        b.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { b.setForeground(pal.accentHover()); }
            @Override public void mouseExited(MouseEvent e) { b.setForeground(pal.accent()); }
        });
        return b;
    }

    /** 1px 极淡水平分隔线 */
    public static JComponent hairline(Color color) {
        JComponent line = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(color);
                g.fillRect(0, 0, getWidth(), 1);
            }
        };
        line.setPreferredSize(new Dimension(10, 1));
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        line.setAlignmentX(Component.LEFT_ALIGNMENT);
        return line;
    }

    /** 无描边色块容器（支持左侧 3px 圆角色条及锚点定位柔和淡入淡出高亮） */
    public static class WashBlock extends JPanel {
        private final Color restFill;
        private Color currentFill;
        private final Color leftBar;
        private final int arc;

        public WashBlock(LayoutManager layout, Color fill, Color leftBar, int arc) {
            super(layout);
            this.restFill = fill;
            this.currentFill = fill;
            this.leftBar = leftBar;
            this.arc = arc;
            setOpaque(false);
        }

        public void flash(Color flashColor) {
            Timer t = new Timer(110, null);
            final int[] step = {0};
            t.addActionListener(e -> {
                step[0]++;
                currentFill = (step[0] % 2 == 1) ? flashColor : restFill;
                repaint();
                if (step[0] >= 6) {
                    t.stop();
                    currentFill = restFill;
                    repaint();
                }
            });
            t.start();
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (currentFill != null) {
                g.setColor(currentFill);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            }
            if (leftBar != null) {
                g.setColor(leftBar);
                g.fillRoundRect(0, 8, 3, Math.max(8, getHeight() - 16), 3, 3);
            }
            g.dispose();
            super.paintComponent(g0);
        }
    }

    /** 1.6 倍行距无框正文段落（精确计算多行折行高度，零裁切、零拉伸） */
    public static class EditorialText extends JTextPane {
        private final int defaultWrapWidth;

        public EditorialText(String text, float fontSize, Color fg, int defaultWrapWidth) {
            this.defaultWrapWidth = defaultWrapWidth;
            setEditable(false);
            setFocusable(false);
            setOpaque(false);
            setBorder(null);
            setMargin(new Insets(0, 0, 0, 0));
            putClientProperty(JTextPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
            setFont(getFont().deriveFont(Font.PLAIN, fontSize));
            setForeground(fg);
            setText(text == null ? "" : text);

            StyledDocument doc = getStyledDocument();
            SimpleAttributeSet attrs = new SimpleAttributeSet();
            StyleConstants.setLineSpacing(attrs, LINE_SPACING_EXTRA);
            StyleConstants.setForeground(attrs, fg);
            doc.setParagraphAttributes(0, doc.getLength(), attrs, false);
        }

        @Override public Dimension getPreferredSize() {
            int w = getWidth() > 80 ? getWidth() : defaultWrapWidth;
            View root = getUI().getRootView(this);
            root.setSize(w, Float.MAX_VALUE);
            int h = (int) Math.ceil(root.getPreferredSpan(View.Y_AXIS));
            return new Dimension(w, Math.max(22, h + 2));
        }

        @Override public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }
    }

    /** 居中限宽阅读画布（最大可读宽度 820px，两侧留足呼吸白边，无横向滚动条） */
    public static class CenteredReadingHost extends JPanel implements Scrollable {
        private final JComponent column;
        private final int maxColumnWidth;

        public CenteredReadingHost(JComponent column, int maxColumnWidth, Color bg) {
            super(null);
            this.column = column;
            this.maxColumnWidth = maxColumnWidth;
            setBackground(bg);
            add(column);
        }

        private int computeColWidth() {
            int hostW = getWidth() > 100 ? getWidth()
                    : (getParent() != null && getParent().getWidth() > 100 ? getParent().getWidth() : maxColumnWidth + 128);
            return Math.min(maxColumnWidth, Math.max(420, hostW - 128));
        }

        @Override public void doLayout() {
            int colW = computeColWidth();
            column.setSize(colW, Short.MAX_VALUE);
            column.doLayout();
            Dimension pref = column.getPreferredSize();
            int x = Math.max(40, (getWidth() - colW) / 2);
            column.setBounds(x, 0, colW, pref.height);
        }

        @Override public Dimension getPreferredSize() {
            int colW = computeColWidth();
            column.setSize(colW, Short.MAX_VALUE);
            Dimension pref = column.getPreferredSize();
            return new Dimension(colW + 80, pref.height + 48);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(120, r.height - 64); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
