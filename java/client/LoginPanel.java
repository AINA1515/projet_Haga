package client;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.ActionListener;

public class LoginPanel extends JPanel {

    private JTextField userField;
    private JTextField passField;
    private JTextField idField;
    private JTextField hostField;
    private JTextField portField;
    private JLabel errorLabel;
    private JButton loginButton;

    public LoginPanel(ActionListener loginAction) {
        setLayout(new GridBagLayout());
        setBackground(new Color(30, 30, 40));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 12, 8, 12);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.gridx = 0;
        gbc.weightx = 1.0;

        int row = 0;

        JLabel title = new JLabel("Connexion");
        title.setFont(new Font("Segoe UI", Font.BOLD, 26));
        title.setForeground(new Color(0, 163, 255));
        title.setHorizontalAlignment(SwingConstants.CENTER);
        gbc.gridy = row++;
        gbc.gridwidth = 1;
        add(title, gbc);

        // ID
        JLabel idLabel = new JLabel("ID :");
        idLabel.setForeground(Color.WHITE);
        idLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        gbc.gridy = row++;
        add(idLabel, gbc);

        idField = new JTextField();
        idField.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        idField.setBackground(new Color(45, 45, 55));
        idField.setForeground(Color.WHITE);
        idField.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        gbc.gridy = row++;
        add(idField, gbc);

        // Nom
        JLabel userLabel = new JLabel("Nom :");
        userLabel.setForeground(Color.WHITE);
        userLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        gbc.gridy = row++;
        add(userLabel, gbc);

        userField = new JTextField();
        userField.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        userField.setBackground(new Color(45, 45, 55));
        userField.setForeground(Color.WHITE);
        userField.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        gbc.gridy = row++;
        add(userField, gbc);

        // Prenom (password)
        JLabel passLabel = new JLabel("Prenom");
        passLabel.setForeground(Color.WHITE);
        passLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        gbc.gridy = row++;
        add(passLabel, gbc);

        passField = new JTextField();
        passField.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        passField.setBackground(new Color(45, 45, 55));
        passField.setForeground(Color.WHITE);
        passField.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        gbc.gridy = row++;
        add(passField, gbc);

        // Admin host
        JLabel hostLabel = new JLabel("Admin host :");
        hostLabel.setForeground(Color.WHITE);
        hostLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        gbc.gridy = row++;
        add(hostLabel, gbc);

        hostField = new JTextField();
        hostField.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        hostField.setBackground(new Color(45, 45, 55));
        hostField.setForeground(Color.WHITE);
        hostField.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        gbc.gridy = row++;
        add(hostField, gbc);

        // Admin port
        JLabel portLabel = new JLabel("Admin port :");
        portLabel.setForeground(Color.WHITE);
        portLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        gbc.gridy = row++;
        add(portLabel, gbc);

        portField = new JTextField("5000");
        portField.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        portField.setBackground(new Color(45, 45, 55));
        portField.setForeground(Color.WHITE);
        portField.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        gbc.gridy = row++;
        add(portField, gbc);

        // Button
        loginButton = new JButton("Se connecter");
        loginButton.setFont(new Font("Segoe UI", Font.BOLD, 15));
        loginButton.setBackground(new Color(0, 163, 255));
        loginButton.setForeground(Color.WHITE);
        loginButton.setFocusPainted(false);
        loginButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        loginButton.setPreferredSize(new Dimension(260, 48));
        gbc.gridy = row++;
        add(loginButton, gbc);

        // Error label
        errorLabel = new JLabel(" ");
        errorLabel.setForeground(Color.RED);
        errorLabel.setHorizontalAlignment(SwingConstants.CENTER);
        gbc.gridy = row++;
        add(errorLabel, gbc);

        loginButton.addActionListener(loginAction);
        passField.addActionListener(loginAction);

        // Setup realtime validation
        setupValidation();
    }

    private void setupValidation() {
        DocumentListener dl = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { validateAndUpdate(); }
            @Override public void removeUpdate(DocumentEvent e) { validateAndUpdate(); }
            @Override public void changedUpdate(DocumentEvent e) { validateAndUpdate(); }
        };
        idField.getDocument().addDocumentListener(dl);
        userField.getDocument().addDocumentListener(dl);
        passField.getDocument().addDocumentListener(dl);
        hostField.getDocument().addDocumentListener(dl);
        portField.getDocument().addDocumentListener(dl);
        // initial validation
        validateAndUpdate();
    }

    private void validateAndUpdate() {
        String user = getUsername();
        String prenom = getPrenom();
        int id = getId();
        String host = getAdminHost();
        int port = getAdminPort();

        if (user == null || user.isEmpty()) {
            setError("Nom vide"); loginButton.setEnabled(false); return;
        }
        if (prenom == null || prenom.isEmpty()) {
            setError("Prénom vide"); loginButton.setEnabled(false); return;
        }
        if (id <= 0) { setError("ID invalide"); loginButton.setEnabled(false); return; }
        if (host == null || host.trim().isEmpty()) { setError("Hôte admin vide"); loginButton.setEnabled(false); return; }
        if (port < 1 || port > 65535) { setError("Port invalide (1-65535)"); loginButton.setEnabled(false); return; }

        // all good
        setError(" ");
        loginButton.setEnabled(true);
    }

    public String getUsername() {
        return userField.getText().trim();
    }

    public String getPrenom() {
        return passField.getText().trim();
    }

    public int getId() {
        try { return Integer.parseInt(idField.getText().trim()); } catch (Exception ex) { return 0; }
    }

    public String getAdminHost() {
        return hostField.getText();
    }

    public int getAdminPort() {
        try {
            return Integer.parseInt(portField.getText().trim());
        } catch (Exception ex) {
            return 5000;
        }
    }

    public void setAdminHost(String host) {
        if (host != null)
            hostField.setText(host);
    }

    public void setAdminPort(int port) {
        portField.setText(Integer.toString(port));
    }

    public void setError(String text) {
        errorLabel.setText(text);
    }
}
