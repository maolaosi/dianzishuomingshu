package com.group8.manual.ui;

import com.group8.manual.service.AnalyticsService;
import com.group8.manual.service.I18nService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * 使用反馈（说明书 3.7 / C12、BR-05）：
 * 描述 10–500 字校验；位置与时间系统生成；先本地落盘"已保存，待同步"，确认后"提交成功"。
 */
public class FeedbackDialog extends JDialog {

    private final AnalyticsService analytics;
    private final I18nService i18n;
    private final Palette pal;
    private final String lang;
    private final String chapterId;

    private final JTextArea area = new JTextArea(6, 40);
    private final JLabel counter = new JLabel("0 / 500");
    private final JLabel message = new JLabel(" ");
    private final JButton submit = new JButton();

    public FeedbackDialog(Window owner, AnalyticsService analytics, I18nService i18n,
                          Palette pal, String lang, String chapterId) {
        super(owner, i18n.ui("feedback", lang), ModalityType.APPLICATION_MODAL);
        this.analytics = analytics;
        this.i18n = i18n;
        this.pal = pal;
        this.lang = lang;
        this.chapterId = chapterId;

        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(pal.panel());
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(area.getFont().deriveFont(14f));
        area.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(pal.border()),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        area.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { sync(); }
            public void removeUpdate(DocumentEvent e) { sync(); }
            public void changedUpdate(DocumentEvent e) { sync(); }
        });

        counter.setForeground(pal.muted());
        submit.setText(i18n.ui("feedbackSubmit", lang));

        JPanel foot = new JPanel(new BorderLayout());
        foot.setOpaque(false);
        foot.add(message, BorderLayout.WEST);
        foot.add(counter, BorderLayout.EAST);

        root.add(new JScrollPane(area), BorderLayout.CENTER);
        root.add(foot, BorderLayout.SOUTH);
        root.add(submit, BorderLayout.NORTH);

        submit.addActionListener(e -> onSubmit());

        setContentPane(root);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(480, 340);
        setLocationRelativeTo(owner);
    }

    private void sync() {
        int n = area.getText().length();
        counter.setText(n + " / 500");
        boolean bad = n < 10 || n > 500;
        counter.setForeground(bad ? pal.warnBorder() : pal.muted());
    }

    private void onSubmit() {
        String content = area.getText();
        int n = content.length();
        if (n < 10 || n > 500) {
            message.setForeground(pal.warnBorder());
            message.setText(i18n.ui("feedbackLenErr", lang));
            return;
        }
        try {
            String id = analytics.saveFeedback(chapterId, content);
            // 本地落盘完成才提示已保存
            message.setForeground(pal.noteBorder());
            message.setText(i18n.ui("feedbackSaved", lang));
            area.setText("");
            analytics.recordEvent("feedback_submit", java.util.Map.of("chapterId", chapterId, "chars", n));
            // 模拟网关确认（Web 版为批量补传 ACK）
            Timer ack = new Timer(1200, e -> {
                analytics.ackFeedback(id);
                message.setForeground(pal.noteBorder());
                message.setText(i18n.ui("feedbackAcked", lang));
            });
            ack.setRepeats(false);
            ack.start();
        } catch (Exception ex) {
            message.setForeground(pal.warnBorder());
            message.setText("保存失败：" + ex.getMessage());
        }
    }
}
