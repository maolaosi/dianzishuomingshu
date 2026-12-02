package com.group8.manual.ui;

import com.group8.manual.data.DataAdapter;
import com.group8.manual.model.Models.Hotspot;
import com.group8.manual.model.Models.Media;

import javax.imageio.ImageIO;
import javax.swing.JPanel;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.function.Consumer;

/**
 * 图片视图（说明书 3.6 / C8）：
 * 缩放绘制 PNG；带结构标注热点时点击热点跳转部件说明；无热点时点击放大模态层。
 */
public class ImageView extends JPanel {
    private final BufferedImage image;
    private final List<Hotspot> hotspots;
    private final Consumer<String> onHotspot;
    private final Runnable onZoom;
    private final Palette pal;
    private double scale = 1.0;

    public ImageView(DataAdapter data, String mediaId, Palette pal,
                     Consumer<String> onHotspot, Runnable onZoom) {
        this.pal = pal;
        this.hotspots = data.media(mediaId).map(Media::hotspots).orElse(null);
        this.onHotspot = onHotspot;
        this.onZoom = onZoom;
        this.image = load(data, mediaId);
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                Hotspot h = hotspotAt(e.getPoint());
                if (h != null && onHotspot != null) onHotspot.accept(h.targetBlockId());
                else if ((hotspots == null || hotspots.isEmpty()) && onZoom != null) onZoom.run();
            }
        });
    }

    private static BufferedImage load(DataAdapter data, String mediaId) {
        String url = data.media(mediaId).map(Media::url).orElse("");
        try (InputStream in = ImageView.class.getResourceAsStream("/" + url)) {
            if (in != null) return ImageIO.read(in);
        } catch (IOException ignored) {}
        BufferedImage fallback = new BufferedImage(480, 320, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = fallback.createGraphics();
        g.setColor(new Color(0xEAF1FA)); g.fillRect(0, 0, 480, 320);
        g.setColor(new Color(0xD93025)); g.drawString("图片加载失败，请刷新重试", 140, 160);
        g.dispose();
        return fallback;
    }

    private Hotspot hotspotAt(Point p) {
        if (hotspots == null) return null;
        Hotspot best = null;
        double bestDist = 18;
        for (Hotspot h : hotspots) {
            double hx = h.x() * getWidth(), hy = h.y() * getHeight();
            double d = Point.distance(p.x, p.y, hx, hy);
            if (d < bestDist) { bestDist = d; best = h; }
        }
        return best;
    }

    @Override public Dimension getPreferredSize() {
        int w = Math.min(640, image.getWidth());
        double s = w / (double) image.getWidth();
        scale = s;
        return new Dimension(w, (int) Math.round(image.getHeight() * s));
    }

    @Override protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        // 卡片底 + 圆角边框
        g.setColor(pal.panel());
        g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
        g.drawImage(image, 0, 0, getWidth(), getHeight(), null);
        g.setColor(pal.border());
        g.setStroke(new BasicStroke(1f));
        g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
        if (hotspots != null && !hotspots.isEmpty()) {
            // 结构标注热点：蓝底白字圆点 + 脉冲环
            int idx = 1;
            for (Hotspot h : hotspots) {
                int cx = (int) (h.x() * getWidth()), cy = (int) (h.y() * getHeight());
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.55f));
                g.setColor(pal.brand());
                g.fillOval(cx - 11, cy - 11, 22, 22);
                g.setComposite(AlphaComposite.SrcOver);
                g.fillOval(cx - 8, cy - 8, 16, 16);
                g.setColor(Color.WHITE);
                g.setFont(g.getFont().deriveFont(11f));
                g.drawString(String.valueOf(idx++), cx - 3, cy + 4);
            }
            // 缩放提示角标
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.6f));
            g.setColor(new Color(0x10151C));
            g.fillRoundRect(getWidth() - 96, 8, 88, 22, 12, 12);
            g.setComposite(AlphaComposite.SrcOver);
            g.setColor(Color.WHITE);
            g.setFont(g.getFont().deriveFont(11f));
            g.drawString("🔍 点击放大", getWidth() - 88, 23);
        }
    }
}
