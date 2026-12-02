package com.group8.manual.ui;

import com.group8.manual.data.DataAdapter;
import com.group8.manual.model.Models.Media;
import com.group8.manual.service.AnalyticsService;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.function.Consumer;

/**
 * 视频卡片（说明书 3.6 / C9、C10）：
 * 点击封面才加载；播放暂停、进度拖动、±10秒、重播、音量、全屏六项控制。
 * 演示模式：MP4 解码不在范围内，以 Swing Timer 计时模拟播放进度。
 */
public class VideoCard extends JPanel {
    private final BufferedImage poster;
    private final int duration;
    private final Palette pal;
    private final String tip;
    private final String demoText;
    private final AnalyticsService analytics;
    private final String mediaId;

    private boolean loaded = false;
    private boolean playing = false;
    private boolean muted = false;
    private int t = 0;
    private Timer clock;

    private JPanel screen;          // 封面 或 演示画面
    private JPanel controls;
    private JSlider slider;
    private JLabel timeLabel;
    private JButton playBtn;
    private Consumer<Boolean> onPlayingChanged; // 供父层在切章时暂停

    public VideoCard(DataAdapter data, String mediaId, Palette pal,
                     String tip, String demoText, AnalyticsService analytics,
                     Consumer<Boolean> onPlayingChanged) {
        this.mediaId = mediaId;
        this.pal = pal;
        this.tip = tip;
        this.demoText = demoText;
        this.analytics = analytics;
        this.onPlayingChanged = onPlayingChanged;
        Media m = data.media(mediaId).orElse(null);
        this.duration = m == null || m.duration() == null ? 0 : m.duration();
        this.poster = loadPoster(data, m);
        setLayout(new BorderLayout(0, 0));
        setBackground(pal.darkScreen());
        buildUi();
    }

    private static BufferedImage loadPoster(DataAdapter data, Media m) {
        String url = m == null || m.poster() == null ? "" : m.poster();
        try (InputStream in = VideoCard.class.getResourceAsStream("/" + url)) {
            if (in != null) return ImageIO.read(in);
        } catch (Exception ignored) {}
        return new BufferedImage(640, 360, BufferedImage.TYPE_INT_RGB);
    }

    private void buildUi() {
        screen = new PosterPanel();
        screen.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        screen.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { loadPlayer(); }
        });
        add(screen, BorderLayout.CENTER);
        controls = buildControls();
        controls.setVisible(false);
        add(controls, BorderLayout.SOUTH);
        setOpaque(false);
    }

    private JPanel buildControls() {
        JPanel bar = new JPanel(new BorderLayout(8, 0));
        bar.setBackground(new Color(0x22303F));
        playBtn = flatBtn("▶", "播放/暂停");
        JButton back = flatBtn("⏪10", "-10s");
        JButton fwd = flatBtn("⏩10", "+10s");
        JButton replay = flatBtn("↻", "重播");
        JButton mute = flatBtn("🔊", "音量");
        JButton fs = flatBtn("⛶", "全屏");

        slider = new JSlider(0, Math.max(1, duration), 0);
        slider.setOpaque(false);
        timeLabel = new JLabel(fmt(0) + " / " + fmt(duration));
        timeLabel.setForeground(pal.darkScreenText());
        timeLabel.setFont(timeLabel.getFont().deriveFont(11f));

        JPanel right = new JPanel(new GridLayout(1, 4, 2, 0));
        right.setOpaque(false);
        right.add(back); right.add(fwd); right.add(replay);

        JPanel right2 = new JPanel(new GridLayout(1, 2, 2, 0));
        right2.setOpaque(false);
        right2.add(mute); right2.add(fs);

        JPanel east = new JPanel(new BorderLayout(6, 0));
        east.setOpaque(false);
        east.add(right, BorderLayout.CENTER);
        east.add(right2, BorderLayout.EAST);

        JPanel north = new JPanel(new BorderLayout(8, 0));
        north.setOpaque(false);
        north.add(playBtn, BorderLayout.WEST);
        north.add(timeLabel, BorderLayout.EAST);

        JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.add(slider, BorderLayout.CENTER);

        bar.add(north, BorderLayout.NORTH);
        bar.add(center, BorderLayout.CENTER);
        bar.add(east, BorderLayout.EAST);
        bar.setBorder(javax.swing.BorderFactory.createEmptyBorder(6, 10, 6, 10));

        clock = new Timer(1000, e -> {
            t = Math.min(duration, t + 1);
            if (t >= duration) { playing = false; clock.stop(); }
            sync();
        });

        playBtn.addActionListener(e -> { if (playing) pause(); else play(); });
        back.addActionListener(e -> { t = Math.max(0, t - 10); sync(); });
        fwd.addActionListener(e -> { t = Math.min(duration, t + 10); sync(); });
        replay.addActionListener(e -> { t = 0; play(); });
        mute.addActionListener(e -> { muted = !muted; mute.setText(muted ? "🔇" : "🔊"); });
        fs.addActionListener(e -> showFullscreen());
        slider.addChangeListener(e -> { if (slider.getValueIsAdjusting()) { t = slider.getValue(); sync(); } });

        return bar;
    }

    private JButton flatBtn(String text, String tooltip) {
        JButton b = new JButton(text);
        b.setToolTipText(tooltip);
        b.setContentAreaFilled(false);
        b.setFocusPainted(false);
        b.setForeground(Color.WHITE);
        b.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 8, 4, 8));
        b.setFont(b.getFont().deriveFont(12f));
        return b;
    }

    private void loadPlayer() {
        if (loaded) return;
        loaded = true;
        analytics.recordEvent("media_load", java.util.Map.of("mediaId", mediaId));
        screen = new DemoScreen();
        SwingUtilities.invokeLater(() -> {
            removeAll();
            add(screen, BorderLayout.CENTER);
            controls.setVisible(true);
            revalidate();
            repaint();
        });
    }

    private void play() {
        if (t >= duration) t = 0;
        playing = true;
        clock.start();
        if (onPlayingChanged != null) onPlayingChanged.accept(true);
        sync();
    }

    private void pause() {
        playing = false;
        clock.stop();
        if (onPlayingChanged != null) onPlayingChanged.accept(false);
        sync();
    }

    private void sync() {
        if (slider != null) slider.setValue(t);
        if (timeLabel != null) timeLabel.setText(fmt(t) + " / " + fmt(duration));
        if (playBtn != null) playBtn.setText(playing ? "⏸" : "▶");
    }

    /** 切章/切语言前暂停当前媒体（说明书 3.6） */
    public void shutdown() {
        if (clock != null) clock.stop();
    }

    private String fmt(int s) {
        s = Math.max(0, s);
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }

    /** 封面视图：海报 + 中央播放圆钮 + 时长/提示角标 */
    private class PosterPanel extends JPanel {
        PosterPanel() { setBackground(pal.darkScreen()); setOpaque(true); }

        @Override public Dimension getPreferredSize() {
            int w = getParent() != null && getParent().getWidth() > 60 ? Math.min(640, getParent().getWidth()) : 640;
            double s = w / (double) Math.max(1, poster.getWidth());
            return new Dimension(w, (int) (poster.getHeight() * s));
        }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.drawImage(poster, 0, 0, getWidth(), getHeight(), null);
            int d = Math.min(getWidth(), getHeight()) / 5;
            int cx = getWidth() / 2, cy = getHeight() / 2;
            g.setColor(new Color(255, 255, 255, 70));
            g.fillOval(cx - d / 2 - 3, cy - d / 2 - 3, d + 6, d + 6);
            g.setColor(new Color(255, 255, 255, 46));
            g.fillOval(cx - d / 2, cy - d / 2, d, d);
            g.setColor(Color.WHITE);
            int tri = d / 4;
            int[] xs = {cx - tri / 2 + tri / 4, cx - tri / 2 + tri / 4, cx + tri};
            int[] ys = {cy - tri, cy + tri, cy};
            g.fillPolygon(xs, ys, 3);
            g.setColor(new Color(16, 21, 28, 190));
            g.fillRoundRect(10, getHeight() - 36, 190, 24, 10, 10);
            g.setColor(Color.WHITE);
            g.setFont(g.getFont().deriveFont(12f));
            g.drawString(tip, 18, getHeight() - 19);
            String dur = fmt(duration);
            int dw = g.getFontMetrics().stringWidth(dur) + 16;
            g.fillRoundRect(getWidth() - dw - 10, getHeight() - 36, dw, 24, 10, 10);
            g.drawString(dur, getWidth() - dw + 2, getHeight() - 19);
        }
    }

    /** 已加载视图：演示画面（实际产品中为 JMF/JavaFX 视频面板） */
    private class DemoScreen extends JPanel {
        DemoScreen() { setBackground(pal.darkScreen()); setOpaque(true); }

        @Override public Dimension getPreferredSize() {
            return new Dimension(640, 360);
        }

        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.setColor(pal.darkScreen());
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(pal.brand());
            g.fillOval(getWidth() / 2 - 24, getHeight() / 2 - 46, 48, 48);
            g.setColor(Color.WHITE);
            g.setFont(g.getFont().deriveFont(Font.BOLD, 18f));
            g.drawString("▶", getWidth() / 2 - 7, getHeight() / 2 - 15);
            g.setColor(pal.darkScreenText());
            g.setFont(g.getFont().deriveFont(13f));
            g.drawString(demoText, getWidth() / 2 - 170, getHeight() / 2 + 36);
        }
    }

    /** 全屏演示窗（Esc/点击退出） */
    private void showFullscreen() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog fs = new JDialog(owner, java.awt.Dialog.ModalityType.MODELESS);
        fs.setUndecorated(true);
        fs.getContentPane().setBackground(pal.darkScreen());
        JLabel label = new JLabel("⛶ 全屏演示 · " + demoText, javax.swing.SwingConstants.CENTER);
        label.setForeground(pal.darkScreenText());
        label.setFont(label.getFont().deriveFont(16f));
        fs.add(label);
        Dimension screen = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
        fs.setSize(screen);
        label.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { fs.dispose(); }
        });
        fs.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(java.awt.event.KeyEvent e) { if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ESCAPE) fs.dispose(); }
        });
        fs.setVisible(true);
        fs.toFront();
    }
}
