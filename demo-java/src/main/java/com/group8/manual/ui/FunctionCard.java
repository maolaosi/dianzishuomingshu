package com.group8.manual.ui;

import com.group8.manual.service.I18nService.TextView;
import com.group8.manual.ui.EditorialKit.EditorialText;
import com.group8.manual.ui.EditorialKit.WashBlock;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 原型：功能卡片（UR-06 步骤配图 + UR-10 动画片段与文字步骤同步高亮）。
 * 左侧为帧序列演示区，右侧为短句步骤；播放时当前步骤高亮，点击步骤可跳转对应画面。
 */
public class FunctionCard extends WashBlock {

    private static final int STEP_MS = 2600;

    private final Palette pal;
    private final List<BufferedImage> frames = new ArrayList<>();
    private final List<JPanel> stepRows = new ArrayList<>();
    private final FrameView view = new FrameView();
    private final Timer timer;
    private final JButton playBtn;
    private int current = 0;

    public FunctionCard(List<String> framePaths, TextView tv, Palette pal, boolean showTitle) {
        super(new BorderLayout(0, 14), null, null, 14);
        this.pal = pal;
        setBorder(BorderFactory.createEmptyBorder(0, 0, 28, 0));

        for (String p : framePaths) {
            try (InputStream in = getClass().getResourceAsStream("/" + p)) {
                if (in != null) frames.add(ImageIO.read(in));
            } catch (Exception ignored) { }
        }

        // 演示区
        JPanel stage = new JPanel(new BorderLayout(0, 8));
        stage.setOpaque(false);
        if (showTitle && tv.title() != null) {
            JLabel t = new JLabel(tv.title());
            t.setFont(t.getFont().deriveFont(Font.BOLD, 20f));
            t.setForeground(pal.ink());
            t.setBorder(BorderFactory.createEmptyBorder(8, 0, 4, 0));
            stage.add(t, BorderLayout.NORTH);
        }
        view.setPreferredSize(new Dimension(760, showTitle ? 300 : 428));
        stage.add(view, BorderLayout.CENTER);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        controls.setOpaque(false);
        playBtn = EditorialKit.ghostButton("暂停", null, pal);
        JButton prev = EditorialKit.ghostButton("上一步", null, pal);
        JButton next = EditorialKit.ghostButton("下一步", null, pal);
        JButton replay = EditorialKit.ghostButton("重播", null, pal);
        controls.add(playBtn); controls.add(prev); controls.add(next); controls.add(replay);
        stage.add(controls, BorderLayout.SOUTH);
        add(stage, BorderLayout.NORTH);

        // 步骤区
        JPanel steps = new JPanel();
        steps.setOpaque(false);
        steps.setLayout(new BoxLayout(steps, BoxLayout.Y_AXIS));
        List<String> items = tv.bullets() == null ? List.of() : tv.bullets();
        for (int i = 0; i < items.size(); i++) {
            final int idx = i;
            JPanel row = new JPanel(new BorderLayout(14, 0));
            row.setOpaque(true);
            row.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            JLabel num = new JLabel(String.valueOf(i + 1), SwingConstants.CENTER);
            num.setFont(num.getFont().deriveFont(Font.BOLD, 18f));
            num.setPreferredSize(new Dimension(30, 30));
            num.setVerticalAlignment(SwingConstants.TOP);
            row.add(num, BorderLayout.WEST);
            row.add(new EditorialText(items.get(i), 17f, pal.ink(), 680), BorderLayout.CENTER);
            row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            MouseAdapter jump = new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { pause(); show(idx); }
            };
            row.addMouseListener(jump);
            row.getComponent(1).addMouseListener(jump);
            stepRows.add(row);
            steps.add(row);
            steps.add(Box.createVerticalStrut(4));
        }
        if (tv.tip() != null && !tv.tip().isBlank()) {
            steps.add(Box.createVerticalStrut(10));
            WashBlock note = new WashBlock(new BorderLayout(), pal.cautionBg(), pal.cautionBar(), 10);
            note.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 14));
            note.setAlignmentX(Component.LEFT_ALIGNMENT);
            note.add(new EditorialText("注意：" + tv.tip(), 15f, pal.cautionInk(), 680), BorderLayout.CENTER);
            steps.add(note);
        }
        add(steps, BorderLayout.CENTER);

        timer = new Timer(STEP_MS, e -> show((current + 1) % Math.max(1, stepCount())));
        playBtn.addActionListener(e -> { if (timer.isRunning()) pause(); else play(); });
        prev.addActionListener(e -> { pause(); show(Math.max(0, current - 1)); });
        next.addActionListener(e -> { pause(); show(Math.min(stepCount() - 1, current + 1)); });
        replay.addActionListener(e -> { show(0); play(); });

        show(0);
        play();
    }

    private int stepCount() { return Math.max(frames.size(), stepRows.size()); }

    private void play() { timer.restart(); playBtn.setText("暂停"); }

    private void pause() { timer.stop(); playBtn.setText("播放"); }

    private void show(int idx) {
        current = idx;
        for (int i = 0; i < stepRows.size(); i++) {
            JPanel r = stepRows.get(i);
            boolean on = i == idx;
            r.setBackground(on ? pal.accentWash() : pal.canvas());
            ((JLabel) r.getComponent(0)).setForeground(on ? pal.accent() : pal.faint());
        }
        view.repaint();
        repaint();
    }

    @Override public void removeNotify() { timer.stop(); super.removeNotify(); }

    /** 帧显示区：等比缩放居中 + 进度点 */
    private class FrameView extends JComponent {
        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int w = getWidth(), h = getHeight();
            g.setColor(pal.subtleWash());
            g.fillRoundRect(0, 0, w, h, 16, 16);
            if (!frames.isEmpty()) {
                BufferedImage img = frames.get(Math.min(current, frames.size() - 1));
                double s = Math.min((double) w / img.getWidth(), (double) h / img.getHeight());
                int iw = (int) (img.getWidth() * s), ih = (int) (img.getHeight() * s);
                Shape clip = new java.awt.geom.RoundRectangle2D.Float(0, 0, w, h, 16, 16);
                g.setClip(clip);
                g.drawImage(img, (w - iw) / 2, (h - ih) / 2, iw, ih, null);
                g.setClip(null);
            }
            // 步骤角标
            String badge = "步骤 " + (current + 1) + " / " + stepCount();
            g.setFont(getFont().deriveFont(Font.BOLD, 13f));
            int bw = g.getFontMetrics().stringWidth(badge) + 20;
            g.setColor(new Color(0, 0, 0, 140));
            g.fillRoundRect(14, 14, bw, 28, 14, 14);
            g.setColor(Color.WHITE);
            g.drawString(badge, 24, 33);
            // 进度点
            int n = stepCount(), dot = 8, gap = 10, total = n * dot + (n - 1) * gap;
            int x = (w - total) / 2;
            for (int i = 0; i < n; i++) {
                g.setColor(i == current ? Color.WHITE : new Color(255, 255, 255, 120));
                g.fillOval(x + i * (dot + gap), h - 22, dot, dot);
            }
            g.dispose();
        }
    }
}
