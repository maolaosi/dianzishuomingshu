package com.group8.manual.ui;

import com.group8.manual.core.Result;
import com.group8.manual.data.DataAdapter;
import com.group8.manual.model.Models.Block;
import com.group8.manual.model.Models.Chapter;
import com.group8.manual.service.AnalyticsService;
import com.group8.manual.service.ChapterService;
import com.group8.manual.service.I18nService;
import com.group8.manual.service.SearchService;
import com.group8.manual.state.ReaderState;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.JToggleButton;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 主阅读界面（说明书 2.2 M1–M4 / 3.8）：
 * 顶栏（品牌、搜索、语言、指引、反馈、主题、版本号）+ 三级目录树 + 正文滚动区。
 */
public class ReaderFrame extends JFrame {

    private final DataAdapter data;
    private final ChapterService chapters;
    private final SearchService search;
    private final I18nService i18n;
    private final AnalyticsService analytics;
    private final ReaderState state;
    private final ThemeManager theme;

    private JPanel header;
    private JTree tree;
    private JScrollPane contentScroll;
    private JPanel contentHost;
    private JLabel breadcrumb;
    private JLabel releaseBadge;
    private JTextField searchField;
    private SearchPopup popup;
    private JToggleButton langZh;
    private JToggleButton langEn;
    private JButton themeBtn;

    private ContentRenderer.Rendered rendered;
    private Timer searchDebounce;
    private boolean syncingTree = false;
    private String lastSearch = "";

    public ReaderFrame(DataAdapter data, ChapterService chapters, SearchService search,
                       I18nService i18n, AnalyticsService analytics, ReaderState state, ThemeManager theme) {
        super("产品电子说明书系统 — " + data.release().manual().productName() + " " + data.release().manual().model());
        this.data = data;
        this.chapters = chapters;
        this.search = search;
        this.i18n = i18n;
        this.analytics = analytics;
        this.state = state;
        this.theme = theme;
        state.releaseId(data.releaseId());
        state.lang(defaultLang());
        buildUi();
        langSync();
        // UC-01 前置条件：首页默认打开第一个章节（产品概述）
        if (state.chapterId() == null && !data.rootChapters().isEmpty()) {
            openChapter(data.rootChapters().get(0).chapterId(), null);
        }
    }

    private String defaultLang() {
        String sys = java.util.Locale.getDefault().toLanguageTag();
        return sys.startsWith("en") ? "en" : "zh-CN";
    }

    private Palette pal() { return Palette.of(theme.isDark()); }

    /* ---------------- UI 构建 ---------------- */

    private void buildUi() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        getContentPane().setLayout(new BorderLayout());
        getContentPane().setBackground(pal().bg());

        buildHeader();
        buildBody();

        searchDebounce = new Timer(250, e -> runSearch()); // 停止输入 250ms 触发（3.4.1）
        searchDebounce.setRepeats(false);
        setSize(1240, 800);
        setLocationRelativeTo(null);
        analytics.recordEvent("app_start", Map.of("releaseId", data.releaseId()));
    }

    private void buildHeader() {
        Palette p = pal();
        header = new JPanel(new BorderLayout(12, 0));
        header.setBackground(p.panel());
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, p.border()),
                BorderFactory.createEmptyBorder(8, 14, 8, 14)));

        /* 左：目录折叠 + 品牌（C1、C2） */
        JButton menu = flatButton("☰", "折叠/展开目录");
        menu.addActionListener(e -> toggleTree());
        var manual = data.release().manual();
        JLabel brand = new JLabel("<html><b style='font-size:14px'>" + esc(manual.productName())
                + "</b><br><font color='#" + hex(p.muted()) + "'>" + esc(manual.model()) + "</font></html>");
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        left.add(menu);
        left.add(brand);
        header.add(left, BorderLayout.WEST);

        /* 中：搜索（C3） */
        searchField = new JTextField(26);
        searchField.setToolTipText(i18n.ui("searchHint", state.lang()));
        searchField.putClientProperty("JTextField.placeholderText", i18n.ui("searchHint", state.lang()));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { debounce(); }
            public void removeUpdate(DocumentEvent e) { debounce(); }
            public void changedUpdate(DocumentEvent e) { debounce(); }
        });
        searchField.addActionListener(e -> runSearch()); // Enter 立即执行
        searchField.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override public void keyPressed(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ESCAPE) popup.hide0();
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_DOWN) popup.moveSelection(1);
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_UP) popup.moveSelection(-1);
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ENTER) {
                    SearchPopup.Row r = popup.currentRow();
                    if (r != null && popup.isVisible()) pick(r);
                }
            }
        });
        JPanel center = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        center.setOpaque(false);
        center.add(searchField);
        header.add(center, BorderLayout.CENTER);

        /* 右：语言（C4）+ 指引（C11）+ 反馈（C12）+ 主题 + 版本（C14） */
        langZh = toggle("中文");
        langEn = toggle("EN");
        javax.swing.ButtonGroup group = new javax.swing.ButtonGroup();
        group.add(langZh); group.add(langEn);
        langZh.addActionListener(e -> switchLanguage("zh-CN"));
        langEn.addActionListener(e -> switchLanguage("en"));

        JButton guide = flatButton("🧭 指引", i18n.ui("guide", state.lang()));
        guide.addActionListener(e -> openGuide());
        JButton feedback = flatButton("✉ 反馈", i18n.ui("feedback", state.lang()));
        feedback.addActionListener(e -> openFeedback());
        themeBtn = flatButton(theme.isDark() ? "☀" : "🌙", "浅色/深色");
        themeBtn.addActionListener(e -> toggleTheme());
        releaseBadge = new JLabel(data.releaseId());
        releaseBadge.setForeground(p.brandText());
        releaseBadge.setBackground(p.brandSoft());
        releaseBadge.setOpaque(true);
        releaseBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(p.border()),
                BorderFactory.createEmptyBorder(3, 10, 3, 10)));
        releaseBadge.setFont(releaseBadge.getFont().deriveFont(Font.PLAIN, 11.5f));
        releaseBadge.setToolTipText("releaseId：当前阅读的不可变发布版本");

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(langZh); right.add(langEn);
        right.add(guide); right.add(feedback); right.add(themeBtn); right.add(releaseBadge);
        header.add(right, BorderLayout.EAST);

        getContentPane().add(header, BorderLayout.NORTH);
    }

    private JButton flatButton(String text, String tooltip) {
        JButton b = new JButton(text);
        b.setToolTipText(tooltip);
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        return b;
    }

    private JToggleButton toggle(String text) {
        JToggleButton t = new JToggleButton(text);
        t.setFocusPainted(false);
        t.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
        return t;
    }

    private void buildBody() {
        Palette p = pal();
        /* 左：三级目录树（C5） */
        DefaultMutableTreeNode root = new DefaultMutableTreeNode(i18n.ui("contents", state.lang()));
        for (Chapter rootCh : data.rootChapters()) {
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(rootCh);
            for (Chapter child : data.childrenOf(rootCh.chapterId())) node.add(new DefaultMutableTreeNode(child));
            root.add(node);
        }
        tree = new JTree(new DefaultTreeModel(root));
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setBackground(p.panel());
        tree.setRowHeight(28);
        tree.setFont(tree.getFont().deriveFont(13f));
        javax.swing.tree.DefaultTreeCellRenderer r = new javax.swing.tree.DefaultTreeCellRenderer() {
            @Override public Component getTreeCellRendererComponent(JTree t, Object value, boolean sel, boolean exp, boolean leaf, int row, boolean focus) {
                Component c = super.getTreeCellRendererComponent(t, value, sel, exp, leaf, row, focus);
                Object user = ((DefaultMutableTreeNode) value).getUserObject();
                if (user instanceof Chapter ch) {
                    setText(chapters.title(ch, state.lang()));
                    if (!sel) setForeground(ch.parentId() == null ? p.text() : p.muted());
                    setFont(getFont().deriveFont(ch.parentId() == null ? Font.BOLD : Font.PLAIN, 13f));
                }
                setOpaque(false);
                setBackgroundNonSelectionColor(p.panel());
                setBackgroundSelectionColor(p.brandSoft());
                setBorderSelectionColor(p.brandSoft());
                setTextNonSelectionColor(p.text());
                setTextSelectionColor(p.brandText());
                return c;
            }
        };
        tree.setCellRenderer(r);
        tree.addTreeSelectionListener(e -> {
            if (syncingTree) return;
            Object user = lastSelectedUser();
            if (user instanceof Chapter ch) openChapter(ch.chapterId(), null);
        });

        JScrollPane treeScroll = new JScrollPane(tree);
        treeScroll.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, p.border()),
                BorderFactory.createEmptyBorder(10, 8, 10, 8)));
        treeScroll.setPreferredSize(new Dimension(230, 0));
        treeScroll.getViewport().setBackground(p.panel());

        /* 右：面包屑 + 正文滚动区 */
        breadcrumb = new JLabel(" ");
        breadcrumb.setBorder(BorderFactory.createEmptyBorder(10, 26, 2, 26));
        breadcrumb.setForeground(p.muted());

        contentHost = new JPanel(new BorderLayout());
        contentHost.setBackground(p.bg());
        contentScroll = new JScrollPane(contentHost);
        contentScroll.setBorder(null);
        contentScroll.getVerticalScrollBar().setUnitIncrement(18);
        contentScroll.getViewport().setBackground(p.bg());

        JPanel right = new JPanel(new BorderLayout());
        right.setBackground(p.bg());
        right.add(breadcrumb, BorderLayout.NORTH);
        right.add(contentScroll, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, treeScroll, right);
        split.setDividerLocation(230);
        split.setBorder(null);
        split.setBackground(p.bg());
        getContentPane().add(split, BorderLayout.CENTER);

        popup = new SearchPopup(p, this::pick);
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(javax.swing.KeyStroke.getKeyStroke("control F"), "search");
        getRootPane().getActionMap().put("search", new javax.swing.AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { searchField.requestFocusInWindow(); }
        });
    }

    private Object lastSelectedUser() {
        TreePath path = tree.getSelectionPath();
        return path == null ? null : ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
    }

    private void toggleTree() {
        JSplitPane split = (JSplitPane) getContentPane().getComponent(1);
        int loc = split.getDividerLocation();
        split.setDividerLocation(loc <= 1 ? 230 : 0);
    }

    /* ---------------- 阅读编排（UC-01 基本流） ---------------- */

    public void openChapter(String chapterId, String anchorBlockId) {
        int reqId = state.nextRequestId();
        analytics.recordEvent("read_start", Map.of("chapterId", chapterId, "lang", state.lang()));
        state.chapterId(chapterId);

        Result<ChapterService.ChapterView> r = chapters.render(chapterId, state.lang(), reqId, state.currentRequestId());
        if (!r.ok()) { toast(r.error().message()); return; }

        breadcrumb.setText(String.join("  ›  ", chapters.breadcrumb(chapterId, state.lang())));
        renderContent(r.data());
        syncTreeSelection(chapterId);
        if (anchorBlockId != null) SwingUtilities.invokeLater(() -> scrollToBlock(anchorBlockId, true));
        else SwingUtilities.invokeLater(() -> contentScroll.getVerticalScrollBar().setValue(0));
    }

    private void renderContent(ChapterService.ChapterView view) {
        if (rendered != null) rendered.disposers().forEach(Runnable::run); // 停掉视频/动画计时器
        ContentRenderer renderer = new ContentRenderer(data, i18n, analytics, pal(), state.lang(),
                id -> scrollToBlock(id, true), this::openGuide, () -> {
            contentHost.revalidate();
            contentHost.repaint();
        });
        renderer.hooks(() -> state.chapterId(), () -> {
            var ch = data.chapter(state.chapterId()).orElse(null);
            return ch == null ? "" : chapters.title(ch, state.lang());
        }, contentHost);
        rendered = renderer.render(view);
        contentHost.removeAll();
        contentHost.add(rendered.panel(), BorderLayout.CENTER);
        contentHost.revalidate();
        contentHost.repaint();
    }

    /** 目录滚动同步（3.3）：程序化选章时抑制反向事件 */
    private void syncTreeSelection(String chapterId) {
        syncingTree = true;
        try {
            java.util.List<TreePath> matches = new java.util.ArrayList<>();
            collectPaths(new TreePath(tree.getModel().getRoot()), chapterId, matches);
            if (!matches.isEmpty()) {
                TreePath path = matches.get(0);
                // 展开祖先节点使目标可见
                TreePath parent = path.getParentPath();
                while (parent != null) { tree.expandPath(parent); parent = parent.getParentPath(); }
                tree.setSelectionPath(path);
                tree.scrollPathToVisible(path);
            }
        } finally {
            syncingTree = false;
        }
    }

    private void collectPaths(TreePath path, String chapterId, java.util.List<TreePath> out) {
        Object node = path.getLastPathComponent();
        Object user = ((DefaultMutableTreeNode) node).getUserObject();
        if (user instanceof Chapter ch && ch.chapterId().equals(chapterId)) out.add(path);
        DefaultMutableTreeNode dm = (DefaultMutableTreeNode) node;
        for (int i = 0; i < dm.getChildCount(); i++) collectPaths(path.pathByAddingChild(dm.getChildAt(i)), chapterId, out);
    }

    /** 定位内容块并短时高亮（3.3 scroll-margin 的桌面等价：额外留出顶栏偏移） */
    public void scrollToBlock(String blockId, boolean flash) {
        if (rendered == null) return;
        JComponent comp = rendered.blocksById().get(blockId);
        if (comp == null) return;
        int topBefore = contentScroll.getViewport().getViewPosition().y;
        comp.scrollRectToVisible(new java.awt.Rectangle(0, Math.max(0, comp.getY() - 0), comp.getWidth(), Math.max(120, comp.getHeight())));
        contentScroll.getVerticalScrollBar().setValue(
                Math.max(0, contentScroll.getViewport().getViewPosition().y - 70));
        if (flash) flashComponent(comp);
    }

    private void flashComponent(JComponent comp) {
        Color original = comp.getBackground();
        javax.swing.Timer t = new javax.swing.Timer(90, null);
        final int[] ticks = {0};
        t.addActionListener(e -> {
            ticks[0]++;
            boolean on = ticks[0] % 2 == 1;
            comp.setBackground(on ? pal().highlight() : original);
            comp.repaint();
            if (ticks[0] > 9) { t.stop(); comp.setBackground(original); }
        });
        t.start();
    }

    /* ---------------- 搜索（C3 / 3.4） ---------------- */

    private void debounce() {
        searchDebounce.stop();
        searchDebounce.start();
    }

    private void runSearch() {
        String q = searchField.getText();
        if (q.isBlank() || q.equals(lastSearch)) {
            if (q.isBlank()) popup.hide0();
            return;
        }
        lastSearch = q;
        analytics.recordEvent("search", Map.of("keyword", q, "chapterId", String.valueOf(state.chapterId())));
        Result<List<SearchService.Hit>> r = search.search(q, state.lang(), 0, 0);
        java.util.List<SearchPopup.Row> rows = new java.util.ArrayList<>();
        if (r.ok()) {
            for (SearchService.Hit h : r.data()) {
                rows.add(new SearchPopup.Row(h.chapterId(), h.blockId(), h.title(),
                        h.snippet(), h.hitCount(), false));
            }
        } else if (Result.ApiError.EMPTY_QUERY.equals(r.error().code())) {
            popup.hide0();
            return;
        } else {
            // 无结果：编辑距离/词频推荐 1–5 条（UR-17）
            for (SearchService.Suggestion s : search.suggest(q, state.lang())) {
                rows.add(new SearchPopup.Row(s.chapterId(), null, s.title(),
                        i18n.ui("suggestions", state.lang()), null, true));
            }
        }
        popup.showResults(rows, searchField);
    }

    private void pick(SearchPopup.Row row) {
        popup.hide0();
        searchField.setText("");
        lastSearch = "";
        if (row.blockId() != null) {
            Block b = data.block(row.blockId()).orElse(null);
            if (b != null && "faq".equals(b.type())) {
                FaqRegistry.setOpen(b.blockId(), true); // 搜索直达自动展开 FAQ
                openChapter(row.chapterId(), b.answerBlockId());
                return;
            }
            openChapter(row.chapterId(), row.blockId());
        } else {
            openChapter(row.chapterId(), null);
        }
    }

    /* ---------------- 语言切换（C4 / 3.5：位置锚点恢复） ---------------- */

    private void switchLanguage(String lang) {
        if (lang.equals(state.lang())) return;
        // PositionAnchor：章节 + 视口相对比例 + FAQ 展开状态
        int max = Math.max(1, contentScroll.getViewport().getView().getHeight() - contentScroll.getViewport().getHeight());
        double ratio = (double) contentScroll.getViewport().getViewPosition().y / max;
        state.lang(lang);
        analytics.recordEvent("lang_switch", Map.of("lang", lang));
        rebuildChrome();
        renderChapterKeepingAnchor(state.chapterId(), ratio);
    }

    private void renderChapterKeepingAnchor(String chapterId, double ratio) {
        var view = chapters.render(chapterId, state.lang(), state.currentRequestId(), state.currentRequestId());
        if (!view.ok()) return;
        renderContent(view.data());
        SwingUtilities.invokeLater(() -> {
            int max2 = Math.max(1, contentScroll.getViewport().getView().getHeight() - contentScroll.getViewport().getHeight());
            contentScroll.getViewport().setViewPosition(new java.awt.Point(0, (int) Math.round(ratio * max2)));
        });
    }

    /** 语言/主题切换后重建顶栏与目录（词典变化） */
    private void rebuildChrome() {
        getContentPane().removeAll();
        buildHeader();
        buildBody();
        getContentPane().add(header, BorderLayout.NORTH);
        // buildBody 又 add 了一次 split；移除重复
        if (getContentPane().getComponentCount() > 2) getContentPane().remove(2);
        langSync();
        openChapter(state.chapterId(), null);
        SwingUtilities.updateComponentTreeUI(this);
        revalidate();
        repaint();
    }

    private void langSync() {
        langZh.setSelected("zh-CN".equals(state.lang()));
        langEn.setSelected("en".equals(state.lang()));
    }

    /* ---------------- 指引 / 反馈 / 主题 ---------------- */

    private void openGuide() {
        new GuideDialog(this, data, i18n, analytics, pal(), state.lang()).setVisible(true);
    }

    private void openFeedback() {
        new FeedbackDialog(this, analytics, i18n, pal(), state.lang(),
                state.chapterId() == null ? "c-overview" : state.chapterId()).setVisible(true);
    }

    private void toggleTheme() {
        if (rendered != null) rendered.disposers().forEach(Runnable::run);
        theme.setDark(!theme.isDark());
        SwingUtilities.updateComponentTreeUI(this);
        getContentPane().removeAll();
        buildHeader();
        buildBody();
        langSync();
        getContentPane().add(header, BorderLayout.NORTH);
        if (getContentPane().getComponentCount() > 2) getContentPane().remove(2);
        openChapter(state.chapterId(), null);
        revalidate();
        repaint();
    }

    private void toast(String message) {
        JLabel toast = new JLabel(message);
        toast.setOpaque(true);
        toast.setBackground(pal().darkScreen());
        toast.setForeground(Color.WHITE);
        toast.setBorder(BorderFactory.createEmptyBorder(10, 22, 10, 22));
        toast.setFont(toast.getFont().deriveFont(13f));
        JComponent glass = getRootPane().getLayeredPane();
        toast.setSize(toast.getPreferredSize());
        toast.setLocation((glass.getWidth() - toast.getWidth()) / 2, glass.getHeight() - 70);
        glass.add(toast, javax.swing.JLayeredPane.POPUP_LAYER);
        javax.swing.Timer t = new javax.swing.Timer(2400, e -> glass.remove(toast));
        t.setRepeats(false);
        t.start();
    }

    private String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;");
    }

    private String hex(Color c) { return Integer.toHexString(c.getRGB()).substring(2); }
}
