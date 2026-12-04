package com.group8.manual.ui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;

/**
 * 极简无框矢量图标引擎：全部采用纯 Java2D 几何路径实时绘制，零乱码框、零锯齿。
 */
public final class UiIcons {

    private UiIcons() {}

    public enum Kind {
        BRAND_WAVE, MENU, SUN, MOON, WARNING, CAUTION, INFO, ARROW_RIGHT
    }

    public static Icon of(Kind kind, int size, Color color) {
        return new Icon() {
            @Override public int getIconWidth() { return size; }
            @Override public int getIconHeight() { return size; }

            @Override public void paintIcon(Component c, Graphics g0, int x, int y) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g.translate(x, y);
                float s = size / 20f;
                g.scale(s, s);
                g.setColor(color);
                g.setStroke(new BasicStroke(1.75f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

                switch (kind) {
                    case BRAND_WAVE -> {
                        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        Path2D p = new Path2D.Float();
                        p.moveTo(2, 7.5f);
                        p.curveTo(6.5f, 3f, 13.5f, 11.5f, 18f, 6.5f);
                        p.moveTo(2, 13.5f);
                        p.curveTo(6.5f, 9f, 13.5f, 17.5f, 18f, 12.5f);
                        g.draw(p);
                    }
                    case MENU -> {
                        line(g, 3, 5, 17, 5);
                        line(g, 3, 10, 17, 10);
                        line(g, 3, 15, 11, 15);
                    }
                    case SUN -> {
                        g.draw(new Ellipse2D.Float(6.2f, 6.2f, 7.6f, 7.6f));
                        line(g, 10, 2, 10, 3.8f); line(g, 10, 16.2f, 10, 18);
                        line(g, 2, 10, 3.8f, 10); line(g, 16.2f, 10, 18, 10);
                        line(g, 4.4f, 4.4f, 5.8f, 5.8f); line(g, 14.2f, 14.2f, 15.6f, 15.6f);
                        line(g, 15.6f, 4.4f, 14.2f, 5.8f); line(g, 5.8f, 14.2f, 4.4f, 15.6f);
                    }
                    case MOON -> {
                        Area m = new Area(new Ellipse2D.Float(3.8f, 3.8f, 12.4f, 12.4f));
                        m.subtract(new Area(new Ellipse2D.Float(8.2f, 2.2f, 11f, 11f)));
                        g.fill(m);
                    }
                    case WARNING -> {
                        Path2D tri = new Path2D.Float();
                        tri.moveTo(10, 2.5f); tri.lineTo(18, 16.8f); tri.lineTo(2, 16.8f); tri.closePath();
                        g.draw(tri);
                        line(g, 10, 8, 10, 12);
                        g.fillOval(9, 14, 2, 2);
                    }
                    case CAUTION -> {
                        Path2D sh = new Path2D.Float();
                        sh.moveTo(10, 2.4f); sh.lineTo(16.4f, 4.8f); sh.lineTo(16.4f, 10.4f);
                        sh.curveTo(16.4f, 14.4f, 13.4f, 16.8f, 10, 18f);
                        sh.curveTo(6.6f, 16.8f, 3.6f, 14.4f, 3.6f, 10.4f);
                        sh.lineTo(3.6f, 4.8f); sh.closePath();
                        g.draw(sh);
                        line(g, 10, 7, 10, 11.2f);
                        g.fill(new Ellipse2D.Float(9f, 13.2f, 2f, 2f));
                    }
                    case INFO -> {
                        g.draw(new Ellipse2D.Float(2.5f, 2.5f, 15f, 15f));
                        line(g, 10, 9.2f, 10, 14.2f);
                        g.fill(new Ellipse2D.Float(9f, 5.8f, 2f, 2f));
                    }
                    case ARROW_RIGHT -> {
                        line(g, 3.5f, 10, 15.5f, 10);
                        line(g, 11.5f, 6, 15.5f, 10);
                        line(g, 11.5f, 14, 15.5f, 10);
                    }
                }
                g.dispose();
            }

            private void line(Graphics2D g, float x1, float y1, float x2, float y2) {
                Path2D l = new Path2D.Float();
                l.moveTo(x1, y1); l.lineTo(x2, y2);
                g.draw(l);
            }
        };
    }
}
