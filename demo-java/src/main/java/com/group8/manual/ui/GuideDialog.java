package com.group8.manual.ui;

import com.group8.manual.data.DataAdapter;
import com.group8.manual.model.Models.Block;
import com.group8.manual.service.AnalyticsService;
import com.group8.manual.service.I18nService;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTextArea;
import javax.swing.WindowConstants;
import javax.imageio.ImageIO;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.List;

/**
 * 分步指引向导（说明书 3.7 / C11）：
 * 复用正文步骤的 stepId、orderNo、文字与配图；上一步/下一步边界禁用；退出后重进从第1步开始。
 */
public class GuideDialog extends JDialog {

    private final List<Block> steps;
    private final DataAdapter data;
    private final I18nService i18n;
    private final AnalyticsService analytics;
    private final Palette pal;
    private final String lang;

    private int index = 0;
    private final JLabel stepBadge = badge();
    private final JTextArea stepText = textArea();
    private final JLabel stepImage = new JLabel("", javax.swing.SwingConstants.CENTER);
    private final JProgressBar progress = new JProgressBar();
    private final JButton prev = new JButton();
    private final JButton next = new JButton();
    private final JButton exit = new JButton();

    public GuideDialog(java.awt.Window owner, DataAdapter data, I18nService i18n,
                       AnalyticsService analytics, Palette pal, String lang) {
        super(owner, i18n.ui("guide", lang), ModalityType.APPLICATION_MODAL);
        this.data = data;
        this.i18n = i18n;
        this.analytics = analytics;
        this.pal = pal;
        this.lang = lang;

        this.steps = data.blocksOf("c-install").stream()
                .filter(b -> "step".equals(b.type()))
                .sorted(java.util.Comparator.comparingInt(Block::orderNo))
                .toList();

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(pal.panel());
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));
        root.add(progress, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);
        stepText.setFont(stepText.getFont().deriveFont(15f));
        stepText.setLineWrap(true);
        stepText.setWrapStyleWord(true);
        stepText.setEditable(false);
        stepText.setOpaque(false);
        stepImage.setPreferredSize(new Dimension(480, 300));

        JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        head.setOpaque(false);
        head.add(stepBadge);
        head.add(new JLabel(i18n.ui("step", lang)));

        center.add(head, BorderLayout.NORTH);
        center.add(stepText, BorderLayout.CENTER);
        center.add(stepImage, BorderLayout.SOUTH);
        root.add(center, BorderLayout.CENTER);

        JPanel nav = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        nav.setOpaque(false);
        prev.addActionListener(e -> { index = Math.max(0, index - 1); paint(); });
        next.addActionListener(e -> { index = Math.min(steps.size() - 1, index + 1); paint(); });
        exit.addActionListener(e -> dispose());
        nav.add(prev); nav.add(exit); nav.add(next);
        root.add(nav, BorderLayout.SOUTH);

        setContentPane(root);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(560, 640);
        setLocationRelativeTo(owner);
        paintStep(0); // 重进从第1步开始
    }

    private void paint() { paintStep(index); }

    private void paintStep(int i) {
        Block s = steps.get(i);
        String text = i18n.text(s.blockId(), lang).content();
        stepText.setText(text);
        stepBadge.setText(String.valueOf(s.orderNo()));
        progress.setMaximum(steps.size());
        progress.setValue(i + 1);
        prev.setText("← " + i18n.ui("guidePrev", lang));
        next.setText(i18n.ui("guideNext", lang) + " →");
        exit.setText(i18n.ui("guideExit", lang));
        prev.setEnabled(i > 0);
        next.setEnabled(i < steps.size() - 1);
        BufferedImage img = loadImage(s.mediaId());
        if (img != null) {
            Image scaled = img.getScaledInstance(440, -1, Image.SCALE_SMOOTH);
            stepImage.setIcon(new ImageIcon(scaled));
        } else {
            stepImage.setIcon(null);
        }
        analytics.recordEvent("guide_step", java.util.Map.of("stepId", String.valueOf(s.stepId()), "index", i));
        repaint();
    }

    private BufferedImage loadImage(String mediaId) {
        if (mediaId == null) return null;
        String url = data.media(mediaId).map(com.group8.manual.model.Models.Media::url).orElse("");
        if (url.isBlank()) return null;
        try (InputStream in = GuideDialog.class.getResourceAsStream("/" + url)) {
            return in == null ? null : ImageIO.read(in);
        } catch (Exception e) { return null; }
    }

    private static JTextArea textArea() { return new JTextArea(); }

    /** 渐变圆形步骤号徽章 */
    private JLabel badge() {
        JLabel l = new JLabel("1", javax.swing.SwingConstants.CENTER) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0;
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setPaint(new java.awt.GradientPaint(0, 0, pal.brand(), getWidth(), getHeight(), pal.brandDark()));
                g.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
                super.paintComponent(g0);
            }
        };
        l.setForeground(Color.WHITE);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 15f));
        l.setPreferredSize(new Dimension(34, 34));
        return l;
    }
}
