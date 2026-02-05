package application;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;

/**
 * Admin chat UI reusing the visual style of the employee client MainPanel.
 */
public class AdminChatPanel extends JPanel {

    private JPanel messagesPanel;
    private JScrollPane scrollPane;
    private JTextField messageField;
    private JButton sendButton;
    private JButton connectButton;
    private JButton disconnectButton;
    private JButton backToLoginButton;

    public AdminChatPanel() {
        setLayout(new BorderLayout());
        setBackground(new Color(25, 25, 35));

        // Header
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(0, 138, 255));
        header.setPreferredSize(new Dimension(400, 60));
        header.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));

        JLabel adminLabel = new JLabel("Administrateur");
        adminLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        adminLabel.setForeground(Color.WHITE);

        JLabel online = new JLabel("● En ligne");
        online.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        online.setForeground(new Color(150, 255, 150));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 18));
        left.setOpaque(false);
        left.add(adminLabel);
        left.add(online);

        header.add(left, BorderLayout.WEST);
        add(header, BorderLayout.NORTH);

        // Messages
        messagesPanel = new JPanel();
        messagesPanel.setLayout(new BoxLayout(messagesPanel, BoxLayout.Y_AXIS));
        messagesPanel.setBackground(new Color(30, 30, 40));
        messagesPanel.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        scrollPane = new JScrollPane(messagesPanel);
        scrollPane.setBorder(null);
        add(scrollPane, BorderLayout.CENTER);

        // Bouton Connecter
        connectButton = new JButton("Se connecter au serveur Admin");
        connectButton.setFont(new Font("Segoe UI", Font.BOLD, 14));
        connectButton.setBackground(new Color(0, 200, 100));
        connectButton.setForeground(Color.WHITE);
        connectButton.setFocusPainted(false);
        connectButton.setCursor(new Cursor(Cursor.HAND_CURSOR));

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 10));
        topPanel.setOpaque(false);
        topPanel.add(connectButton);
        disconnectButton = new JButton("Se déconnecter");
        disconnectButton.setFont(new Font("Segoe UI", Font.BOLD, 14));
        disconnectButton.setBackground(new Color(200, 80, 80));
        disconnectButton.setForeground(Color.WHITE);
        disconnectButton.setFocusPainted(false);
        disconnectButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        disconnectButton.setEnabled(false);
        topPanel.add(disconnectButton);
        backToLoginButton = new JButton("Retour au login");
        backToLoginButton.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        backToLoginButton.setBackground(new Color(80, 80, 80));
        backToLoginButton.setForeground(Color.WHITE);
        backToLoginButton.setFocusPainted(false);
        backToLoginButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        topPanel.add(backToLoginButton);
        add(topPanel, BorderLayout.SOUTH);

        // Input message
        JPanel inputPanel = new JPanel(new BorderLayout(8, 8));
        inputPanel.setBackground(new Color(35, 35, 45));
        inputPanel.setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));

        messageField = new JTextField();
        messageField.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        messageField.setBackground(new Color(50, 50, 60));
        messageField.setForeground(Color.WHITE);
        messageField.setCaretColor(Color.WHITE);
        messageField.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 12));

        sendButton = new JButton("✈");
        sendButton.setFont(new Font("Segoe UI", Font.BOLD, 18));
        sendButton.setPreferredSize(new Dimension(50, 50));
        sendButton.setBackground(new Color(0, 163, 255));
        sendButton.setForeground(Color.WHITE);
        sendButton.setFocusPainted(false);
        sendButton.setBorderPainted(false);
        sendButton.setCursor(new Cursor(Cursor.HAND_CURSOR));

        inputPanel.add(messageField, BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);

        add(inputPanel, BorderLayout.NORTH);
    }

    public JButton getConnectButton() {
        return connectButton;
    }

    public JButton getSendButton() {
        return sendButton;
    }

    public JTextField getMessageField() {
        return messageField;
    }

    public JButton getDisconnectButton() {
        return disconnectButton;
    }

    public JButton getBackToLoginButton() {
        return backToLoginButton;
    }

    public void addMessageBubble(String text, boolean isMine) {
        // header (name + date) above the message
        String ts = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date());
        JLabel header = new JLabel((isMine ? "Admin" : "Employé") + "   " + ts);
        header.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        header.setForeground(new Color(180, 180, 180));

        JPanel bubble = new JPanel(new BorderLayout());
        bubble.setOpaque(true);
        bubble.setBackground(isMine ? new Color(0, 163, 255) : new Color(55, 55, 65));
        String html = text.replace("\n", "<br/>");
        JLabel label = new JLabel("<html><div style='padding:10px; color:white'>" + html + "</div></html>");
        bubble.add(label, BorderLayout.CENTER);

        // vertical box: header above bubble
        JPanel vbox = new JPanel();
        vbox.setLayout(new BoxLayout(vbox, BoxLayout.Y_AXIS));
        vbox.setOpaque(false);
        header.setAlignmentX(isMine ? Component.RIGHT_ALIGNMENT : Component.LEFT_ALIGNMENT);
        bubble.setAlignmentX(isMine ? Component.RIGHT_ALIGNMENT : Component.LEFT_ALIGNMENT);
        vbox.add(header);
        vbox.add(Box.createVerticalStrut(4));
        vbox.add(bubble);

        JPanel container = new JPanel(new FlowLayout(isMine ? FlowLayout.RIGHT : FlowLayout.LEFT));
        container.setOpaque(false);
        container.add(vbox);

        messagesPanel.add(container);
        messagesPanel.revalidate();
        messagesPanel.repaint();

        SwingUtilities.invokeLater(
                () -> scrollPane.getVerticalScrollBar().setValue(scrollPane.getVerticalScrollBar().getMaximum()));
    }

    public void addSystemMessage(String text) {
        JLabel msg = new JLabel(text);
        msg.setFont(new Font("Segoe UI", Font.ITALIC, 13));
        msg.setForeground(new Color(180, 180, 180));
        msg.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel p = new JPanel(new FlowLayout());
        p.setOpaque(false);
        p.add(msg);
        messagesPanel.add(p);
        messagesPanel.revalidate();
        messagesPanel.repaint();
    }

    public void clearMessages() {
        messagesPanel.removeAll();
        messagesPanel.revalidate();
        messagesPanel.repaint();
    }
}
