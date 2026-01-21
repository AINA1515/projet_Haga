package application;

import java.awt.*;
import java.io.IOException;
import java.io.PrintWriter;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.util.ArrayList;
import java.util.List;
import employe.Employe;
import serveur.ServeurSocket;
import db.DBHelper;
import java.util.HashMap;
import java.util.Map;

public class ApplicationPrincipale extends JFrame {
    private ServeurSocket serveur;
    private CardLayout cardLayout;
    private JPanel mainPanel;

    private List<Employe> employes = new ArrayList<>();
    private List<ApplicationEmploye> applications = new ArrayList<>();
    private Map<Integer, List<ApplicationEmploye>> appsByEmployee = new HashMap<>();
    private int dashboardEmployeeId = 0;

    private JPanel panelLogin;
    private JPanelListeEmployes panelListe;
    private JPanel panelDashboard;
    private JPanel panelChatAdmin;
    private JPanel panelChatEmployee;
    private employe.Employe currentChatEmploye;
    private java.util.Map<Integer, StringBuilder> chatHistories = new HashMap<>();
    private JLabel dbStatusLabel;

    public ApplicationPrincipale() {
        setTitle("Gestion des Employés");
        setSize(900, 640);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        try {
            UIManager.setLookAndFeel(new com.formdev.flatlaf.FlatLightLaf());
        } catch (Exception ignored) {
        }

        cardLayout = new CardLayout();
        mainPanel = new JPanel(cardLayout);
        mainPanel.setBorder(new EmptyBorder(20, 20, 20, 20));

        panelLogin = creerPanelLogin();
        panelListe = new JPanelListeEmployes(cardLayout, mainPanel, employes, this);
        panelDashboard = creerPanelDashboard();
        panelChatAdmin = creerPanelChatAdmin();
        panelChatEmployee = creerPanelChatEmployee();

        mainPanel.add(panelLogin, "LOGIN");
        mainPanel.add(panelListe, "LISTE");
        mainPanel.add(panelDashboard, "DASHBOARD");
        mainPanel.add(panelChatAdmin, "CHAT_ADMIN");
        mainPanel.add(panelChatEmployee, "CHAT_EMPLOYEE");

        add(mainPanel);
        cardLayout.show(mainPanel, "LOGIN");
    }

    // ================= LOGIN =================
    private JPanel creerPanelLogin() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(15, 15, 15, 15);

        JLabel title = new JLabel("Connexion Admin");
        title.setFont(new Font("Segoe UI", Font.BOLD, 28));
        gbc.gridwidth = 2;
        panel.add(title, gbc);

        gbc.gridy = 1;
        gbc.gridwidth = 1;
        panel.add(new JLabel("Login :"), gbc);

        JTextField login = new JTextField(15);
        gbc.gridx = 1;
        panel.add(login, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        panel.add(new JLabel("Mot de passe :"), gbc);

        JPasswordField mdp = new JPasswordField(15);
        gbc.gridx = 1;
        panel.add(mdp, gbc);

        JButton btn = new JButton("Se connecter");
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 2;
        panel.add(btn, gbc);

        btn.addActionListener(e -> {
            try {
                // verify admin credentials from DB
                if (!DBHelper.verifyAdmin(login.getText(), new String(mdp.getPassword()))) {
                    JOptionPane.showMessageDialog(this, "Identifiants incorrects");
                    return;
                }
            } catch (Exception ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(this, "Erreur base de données");
                return;
            }

            // proceed to show list
            employes.clear();
            // DEBUG: ajouter un employé factice pour vérifier l'affichage
            employes.add(new Employe(1, "Employe de test", null));

            try {
                serveur = new ServeurSocket(5000, employes, this);
                serveur.start(); // THREAD serveur
            } catch (IOException ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(this, "Erreur serveur");
                return;
            }

            // Rafraîchit la liste toutes les 1s
            new Timer(1000, ev -> panelListe.rafraichirListe(cardLayout, mainPanel)).start();

            cardLayout.show(mainPanel, "LISTE");
        });

        return panel;
    }

    // ================= DASHBOARD =================
    private JPanel creerPanelDashboard() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));

        JLabel title = new JLabel("Applications en cours", JLabel.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));

        JButton retour = new JButton("← Retour");
        retour.addActionListener(e -> cardLayout.show(mainPanel, "LISTE"));

        // bouton de discussion admin supprimé — pas nécessaire

        JPanel top = new JPanel(new BorderLayout());
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT));

        left.add(retour);
        // right panel remains for layout spacing

        top.add(left, BorderLayout.WEST);
        top.add(title, BorderLayout.CENTER);
        top.add(right, BorderLayout.EAST);

        panel.add(top, BorderLayout.NORTH);

        JTextField filtre = new JTextField();
        filtre.setBorder(BorderFactory.createTitledBorder("Filtrer par application"));
        panel.add(filtre, BorderLayout.SOUTH);

        JPanel liste = new JPanel();
        liste.setLayout(new BoxLayout(liste, BoxLayout.Y_AXIS));

        JScrollPane scroll = new JScrollPane(liste);
        panel.add(scroll, BorderLayout.CENTER);

        Runnable refresh = () -> {
            liste.removeAll();
            String f = filtre.getText().toLowerCase();

            for (ApplicationEmploye app : applications) {
                if (!app.nom.toLowerCase().contains(f))
                    continue;

                JPanel row = new JPanel(new GridLayout(1, 5));
                row.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
                row.add(new JLabel(app.nom));
                row.add(new JLabel(app.statut));
                row.add(new JLabel(app.memoire));
                row.add(new JLabel(app.cpu));

                JButton histBtn = new JButton("Voir historique d'usage");
                histBtn.addActionListener(ev -> {
                    if (dashboardEmployeeId > 0) {
                        openAppUsageDialog(dashboardEmployeeId, app.nom);
                    } else {
                        JOptionPane.showMessageDialog(this, "Aucun employé sélectionné pour l'historique.");
                    }
                });
                row.add(histBtn);

                liste.add(row);
            }
            liste.revalidate();
        };

        filtre.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                refresh.run();
            }

            public void removeUpdate(DocumentEvent e) {
                refresh.run();
            }

            public void changedUpdate(DocumentEvent e) {
            }
        });

        chargerApplicationsBrutes();
        refresh.run();

        return panel;
    }

    private void chargerApplicationsBrutes() {
        applications.clear();
        applications.add(new ApplicationEmploye("Chrome.exe", "Actif", "520 MB", "8%"));
        applications.add(new ApplicationEmploye("IntelliJ IDEA", "Actif", "1.2 GB", "15%"));
        applications.add(new ApplicationEmploye("Slack.exe", "Actif", "340 MB", "3%"));
        applications.add(new ApplicationEmploye("Teams.exe", "Actif", "410 MB", "6%"));
        applications.add(new ApplicationEmploye("Spotify.exe", "Arrière-plan", "180 MB", "1%"));
    }

    /**
     * Called by server when an employee reports running applications.
     * Expected format: APP:<nomApp>:<statut>:<memoire>:<cpu>
     */
    public void onEmployeeAppReport(employe.Employe emp, String line) {
        try {
            String payload = line.substring(4); // skip APP:
            String[] parts = payload.split(":", 4);
            if (parts.length >= 4) {
                String nomApp = parts[0];
                String statut = parts[1];
                String mem = parts[2];
                String cpu = parts[3];
                ApplicationEmploye app = new ApplicationEmploye(nomApp, statut, mem, cpu);
                int id = emp.getId();
                appsByEmployee.computeIfAbsent(id, k -> new java.util.ArrayList<>()).clear();
                appsByEmployee.get(id).add(app);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    /**
     * Return the list of applications reported by the given employee id.
     */
    public List<ApplicationEmploye> getAppsForEmployee(int employeeId) {
        return appsByEmployee.getOrDefault(employeeId, new ArrayList<>());
    }

    /**
     * Show the dashboard and populate it with the applications reported by the
     * given employee.
     */
    public void showDashboardForEmployee(int employeeId) {
        java.util.List<ApplicationEmploye> apps = getAppsForEmployee(employeeId);
        if (apps == null || apps.isEmpty()) {
            chargerApplicationsBrutes();
        } else {
            applications.clear();
            applications.addAll(apps);
        }
        // remember which employee the dashboard is currently showing
        this.dashboardEmployeeId = employeeId;
        cardLayout.show(mainPanel, "DASHBOARD");
    }

    /**
     * Opens a dialog to query aggregated app usage from the DB for the given employee and app name.
     */
    public void openAppUsageDialog(int employeeId, String appName) {
        SwingUtilities.invokeLater(() -> {
            JPanel panel = new JPanel(new GridLayout(4, 2, 5, 5));
            panel.add(new JLabel("App name:"));
            JTextField appField = new JTextField(appName);
            panel.add(appField);
            panel.add(new JLabel("From (yyyy-mm-dd):"));
            JTextField fromField = new JTextField();
            panel.add(fromField);
            panel.add(new JLabel("To (yyyy-mm-dd):"));
            JTextField toField = new JTextField();
            panel.add(toField);
            panel.add(new JLabel("Group by:"));
            JComboBox<String> groupBox = new JComboBox<>(new String[]{"day", "hour"});
            panel.add(groupBox);

            int res = JOptionPane.showConfirmDialog(this, panel, "Requête d'usage d'application", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (res != JOptionPane.OK_OPTION) return;

            String app = appField.getText().trim();
            String fromS = fromField.getText().trim();
            String toS = toField.getText().trim();
            String group = (String) groupBox.getSelectedItem();
            try {
                java.sql.Timestamp fromTs = fromS.isEmpty() ? new java.sql.Timestamp(0) : java.sql.Timestamp.valueOf(fromS + " 00:00:00");
                java.sql.Timestamp toTs = toS.isEmpty() ? new java.sql.Timestamp(System.currentTimeMillis()) : java.sql.Timestamp.valueOf(toS + " 23:59:59");
                java.util.List<String[]> rows = db.DBHelper.getAppUsageAggregated(employeeId, app, fromTs, toTs, group);
                StringBuilder sb = new StringBuilder();
                sb.append(String.format("Période | Moyenne mémoire (MB) | Moyenne CPU (%%) | Échantillons\n"));
                for (String[] r : rows) {
                    sb.append(String.format("%s | %s | %s | %s\n", r[0], r[1], r[2], r[3]));
                }
                JTextArea ta = new JTextArea(sb.toString());
                ta.setEditable(false);
                JScrollPane sp = new JScrollPane(ta);
                sp.setPreferredSize(new Dimension(600, 300));
                JOptionPane.showMessageDialog(this, sp, "Résultats agrégés", JOptionPane.PLAIN_MESSAGE);
            } catch (Exception ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(this, "Erreur lors de la requête : " + ex.getMessage());
            }
        });
    }

    // ================= CHAT ADMIN =================
    private JPanel creerPanelChatAdmin() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));

        JLabel title = new JLabel("Discussion avec l'Admin", JLabel.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));
        panel.add(title, BorderLayout.NORTH);

        JTextArea zoneChat = new JTextArea();
        zoneChat.setEditable(false);
        zoneChat.setFont(new Font("Segoe UI", Font.PLAIN, 15));

        JScrollPane scroll = new JScrollPane(zoneChat);
        panel.add(scroll, BorderLayout.CENTER);

        JTextField message = new JTextField();
        JButton envoyer = new JButton("Envoyer");

        JPanel bas = new JPanel(new BorderLayout(5, 5));
        bas.add(message, BorderLayout.CENTER);
        bas.add(envoyer, BorderLayout.EAST);

        panel.add(bas, BorderLayout.SOUTH);

        JButton retour = new JButton("← Retour dashboard");
        retour.addActionListener(e -> cardLayout.show(mainPanel, "DASHBOARD"));
        panel.add(retour, BorderLayout.WEST);

        envoyer.addActionListener(e -> {
            if (!message.getText().isEmpty()) {
                zoneChat.append("Employé : " + message.getText() + "\n");
                zoneChat.append("Admin : Message reçu.\n\n");
                message.setText("");
            }
        });

        return panel;
    }

    // ================= CHAT PAR EMPLOYÉ =================
    private JPanel creerPanelChatEmployee() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));

        JLabel title = new JLabel("Chat employé", JLabel.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));
        panel.add(title, BorderLayout.NORTH);

        // Zone de chat (instance conservée)
        JTextArea zoneChat = new JTextArea();
        zoneChat.setEditable(false);
        zoneChat.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        zoneChat.setLineWrap(true);
        zoneChat.setWrapStyleWord(true);

        JScrollPane scroll = new JScrollPane(zoneChat);
        panel.add(scroll, BorderLayout.CENTER);

        // DB status label (initially empty)
        dbStatusLabel = new JLabel("");
        dbStatusLabel.setForeground(Color.RED);
        dbStatusLabel.setVisible(false);
        panel.add(dbStatusLabel, BorderLayout.NORTH);

        JTextField messageField = new JTextField();
        JButton envoyerBtn = new JButton("Envoyer");

        JPanel bas = new JPanel(new BorderLayout(5, 5));
        bas.add(messageField, BorderLayout.CENTER);
        bas.add(envoyerBtn, BorderLayout.EAST);
        panel.add(bas, BorderLayout.SOUTH);

        JButton retour = new JButton("← Retour Liste");
        retour.addActionListener(e -> cardLayout.show(mainPanel, "LISTE"));
        panel.add(retour, BorderLayout.WEST);

        // Méthode d’envoi centralisée
        Runnable sendAction = () -> envoyerMessage(zoneChat, messageField);

        envoyerBtn.addActionListener(e -> sendAction.run());
        messageField.addActionListener(e -> sendAction.run()); // Entrée = envoyer

        return panel;
    }

    /**
     * Called by server code when a DB save fails for an employee message.
     * This will show a brief visible error in the chat UI.
     */
    public void notifyDBSaveFailure(Employe emp, String reason) {
        System.err.println("DB save failure for " + emp.getNom() + " (id=" + emp.getId() + "): " + reason);
        // Show a visible label for a short time on the EDT
        SwingUtilities.invokeLater(() -> {
            if (dbStatusLabel != null) {
                dbStatusLabel.setText("Échec sauvegarde DB pour " + emp.getNom() + ": " + reason);
                dbStatusLabel.setVisible(true);
                // hide after 5 seconds
                new Timer(5000, e -> dbStatusLabel.setVisible(false)).start();
            }
        });
    }

    private void envoyerMessage(JTextArea zoneChat, JTextField messageField) {
        if (currentChatEmploye == null)
            return;

        String text = messageField.getText().trim();
        if (text.isEmpty())
            return;

        int id = currentChatEmploye.getId();

        // Historique
        chatHistories.computeIfAbsent(id, k -> new StringBuilder())
                .append("Admin: ").append(text).append("\n");

        zoneChat.setText(chatHistories.get(id).toString());
        zoneChat.setCaretPosition(zoneChat.getDocument().getLength());
        messageField.setText("");

        // Persist admin message to DB if possible
        try {
            // ensure DB id exists
            if (id <= 0 || !DBHelper.employeeExists(id)) {
                int ensured = DBHelper.ensureEmployeeExists(currentChatEmploye.getNom(),
                        currentChatEmploye.getSocket() == null ? ""
                                : currentChatEmploye.getSocket().getInetAddress().getHostAddress());
                if (ensured > 0) {
                    id = ensured;
                    currentChatEmploye.setId(ensured);
                }
            }
            if (id > 0) {
                DBHelper.saveMessage(id, text, true);
            } else {
                System.err.println("Impossible d'enregistrer le message admin: employee DB id inconnu pour "
                        + currentChatEmploye.getNom());
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }

        // Envoi réseau (thread séparé)
        new Thread(() -> envoyerVersSocket(currentChatEmploye, text)).start();
    }

    private void envoyerVersSocket(Employe emp, String text) {
        try {
            if (emp.getSocket() != null && !emp.getSocket().isClosed()) {
                PrintWriter out = new PrintWriter(emp.getSocket().getOutputStream(), true);
                out.println("ADMIN:" + text);
            }
        } catch (Exception e) {
            System.err.println("Erreur envoi message à " + emp.getId());
        }
    }

    public void openChatFor(Employe e) {
        this.currentChatEmploye = e;
        int id = e.getId();
        // Load history from DB
        try {
            java.util.List<String> rows = DBHelper.loadMessages(id);
            StringBuilder sb = new StringBuilder();
            for (String r : rows)
                sb.append(r).append("\n");
            chatHistories.put(id, sb);
        } catch (Exception ex) {
            // fall back to in-memory history
            chatHistories.putIfAbsent(id, new StringBuilder());
        }
        // find the text area in panelChatEmployee and load history
        for (Component c : panelChatEmployee.getComponents()) {
            if (c instanceof JScrollPane) {
                JScrollPane sp = (JScrollPane) c;
                JViewport vp = sp.getViewport();
                Component view = vp.getView();
                if (view instanceof JTextArea) {
                    JTextArea ta = (JTextArea) view;
                    ta.setText(chatHistories.get(id).toString());
                }
            }
        }
        cardLayout.show(mainPanel, "CHAT_EMPLOYEE");
    }

    // Called by server thread when a message arrives from an employee
    public void onEmployeeMessage(Employe emp, String message) {
        int id = emp.getId();
        // append to DB-backed history in-memory cache
        chatHistories.computeIfAbsent(id, k -> new StringBuilder())
                .append("Employé: ").append(message).append("\n");

        // if we're currently chatting with this employee, update UI on EDT
        if (currentChatEmploye != null && currentChatEmploye.getId() == id) {
            SwingUtilities.invokeLater(() -> {
                // find text area and update
                for (Component c : panelChatEmployee.getComponents()) {
                    if (c instanceof JScrollPane) {
                        JScrollPane sp = (JScrollPane) c;
                        JViewport vp = sp.getViewport();
                        Component view = vp.getView();
                        if (view instanceof JTextArea) {
                            JTextArea ta = (JTextArea) view;
                            ta.setText(chatHistories.get(id).toString());
                            ta.setCaretPosition(ta.getDocument().getLength());
                        }
                    }
                }
            });
        }
    }

    public ServeurSocket getServeur() {
        return serveur;
    }

    public void setServeur(ServeurSocket serveur) {
        this.serveur = serveur;
    }

    // Expose the internal employees list for test helpers or external code
    public java.util.List<employe.Employe> getEmployesList() {
        return employes;
    }
}
