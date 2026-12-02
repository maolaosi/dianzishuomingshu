package com.group8.manual.ui;

import com.group8.manual.service.SearchService;

import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;

/**
 * 搜索浮层（说明书 3.4 / C3）：
 * 结果行 = 章节标题 + 含命中词的摘要 + 命中次数；无结果显示推荐章节（1–5 条）。
 */
public class SearchPopup extends JWindow {

    public record Row(String chapterId, String blockId, String title, String snippet, Integer hitCount, boolean suggestion) {}

    private final DefaultListModel<Row> model = new DefaultListModel<>();
    private final JList<Row> list = new JList<>(model);
    private final Color bg;
    private final Color text;
    private final Color muted;
    private final Color brand;

    public SearchPopup(Palette pal, Consumer<Row> onPick) {
        this.bg = pal.panel();
        this.text = pal.text();
        this.muted = pal.muted();
        this.brand = pal.brand();
        list.setCellRenderer(new Renderer());
        list.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() >= 1) {
                    Row r = list.getSelectedValue();
                    hide0();
                    if (r != null) onPick.accept(r);
                }
            }
        });
        JScrollPane sc = new JScrollPane(list);
        sc.setBorder(null);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(bg);
        root.add(sc, BorderLayout.CENTER);
        setContentPane(root);
    }

    public void showResults(List<Row> rows, Component anchor) {
        model.clear();
        rows.forEach(model::addElement);
        showAt(anchor, rows.size());
    }

    public void hide0() { setVisible(false); }

    private void showAt(Component anchor, int rows) {
        if (rows == 0) { hide0(); return; }
        int height = Math.min(360, rows * 44 + 12);
        Point loc = anchor.getLocationOnScreen();
        setSize(Math.max(420, anchor.getWidth()), height);
        setLocation(loc.x, loc.y + anchor.getHeight() + 4);
        setVisible(true);
        toFront();
    }

    /** HTML 行渲染：<b> 标题 + 摘要（命中词标色加粗）+ 命中数 */
    private class Renderer extends DefaultListCellRenderer {
        @Override public Component getListCellRendererComponent(JList<?> l, Object value, int index,
                                                                boolean sel, boolean focus) {
            Row r = (Row) value;
            String hit = r.hitCount() == null ? "" :
                    "<font color='#" + Integer.toHexString(brand.getRGB()).substring(2) + "'>　" + r.hitCount() + " 处命中</font>";
            String kindBadge = r.suggestion() ? "<font color='#8a6a10'>　推荐</font>" : "";
            String html = "<html><b style='font-size:12px'>" + esc(r.title()) + "</b>" + hit + kindBadge +
                    "<br><font color='#" + Integer.toHexString(muted.getRGB()).substring(2) + "'>" +
                    esc(r.snippet() == null ? "" : r.snippet()) + "</font></html>";
            JLabel lbl = (JLabel) super.getListCellRendererComponent(l, html, index, sel, focus);
            lbl.setBackground(sel ? brand.brighter().brighter() : bg);
            lbl.setForeground(text);
            lbl.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 12, 8, 12));
            lbl.setVerticalTextPosition(SwingConstants.TOP);
            return lbl;
        }

        private String esc(String s) {
            return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }
    }

    public boolean isFocusedOnList() { return list.hasFocus(); }

    public void moveSelection(int delta) {
        int i = list.getSelectedIndex() + delta;
        if (i >= 0 && i < model.size()) {
            list.setSelectedIndex(i);
            list.ensureIndexIsVisible(i);
        }
    }

    public Row currentRow() { return list.getSelectedValue(); }
}
