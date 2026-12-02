package com.group8.manual.ui;

import com.group8.manual.data.DataAdapter;
import com.group8.manual.model.Models.Media;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 动画卡片（说明书 3.6 / UR-10）：
 * segments 指定步骤片段；Swing Timer 循环帧序列，与步骤高亮同步（演示：s2 滤网推入）。
 */
public class AnimationCard extends JPanel {
    private final Timer timer;
    private final List<BufferedImage> frames = new ArrayList<>();
    private FrameView view; // 构造器中创建（依赖 pal，不能用字段初始化器提前实例化）
    private final Palette pal;
    private final String tip;
    private int idx = 0;

    public AnimationCard(DataAdapter data, String mediaId, Palette pal, String tip) {
        this.pal = pal;
        this.tip = tip;
        this.view = new FrameView();
        setLayout(new BorderLayout());
        add(view, BorderLayout.CENTER);
        Media m = data.media(mediaId).orElse(null);
        if (m != null && m.url() != null && !m.url().isBlank()) {
            BufferedImage first = load(m.url());
            if (first != null) frames.add(first);
        }
        // 帧序列：anim_0..anim_3（与资源约定一致；实际产品按 segments[from..to] 装载）
        for (int i = 0; i < 4; i++) {
            BufferedImage f = load("assets/anim_" + i + ".png");
            if (f != null && !frames.contains(f)) frames.add(f);
        }
        timer = new Timer(420, e -> {
            if (frames.size() > 1) {
                idx = (idx + 1) % frames.size();
                view.repaint();
            }
        });
        if (frames.size() > 1) timer.start();
        setOpaque(false);
    }

    private static BufferedImage load(String url) {
        try (InputStream in = AnimationCard.class.getResourceAsStream("/" + url)) {
            if (in != null) return ImageIO.read(in);
        } catch (Exception ignored) {}
        return null;
    }

    public void shutdown() { timer.stop(); }

    private class FrameView extends JPanel {
        FrameView() { setBackground(pal.darkScreen()); setOpaque(true); }

        @Override public Dimension getPreferredSize() {
            int w = getParent() != null && getParent().getWidth() > 60 ? Math.min(560, getParent().getWidth()) : 560;
            BufferedImage f = frames.isEmpty() ? null : frames.get(idx);
            int h = f == null ? 320 : (int) Math.round(w * f.getHeight() / (double) f.getWidth());
            return new Dimension(w, h);
        }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            BufferedImage f = frames.isEmpty() ? null : frames.get(idx);
            if (f != null) g.drawImage(f, 0, 0, getWidth(), getHeight(), null);
            g.setColor(pal.brand());
            g.fillRoundRect(10, 10, 236, 24, 12, 12);
            g.setColor(Color.WHITE);
            g.setFont(g.getFont().deriveFont(12f));
            g.drawString("🎬 " + tip, 18, 26);
        }
    }
}
