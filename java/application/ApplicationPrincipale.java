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
import serveur.SSHExecutor;
import db.DBHelper;
import java.util.HashMap;
import java.util.Map;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;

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
    // admin netcat process for messages (optional)
    private Process ncProcessAdmin;
    private BufferedWriter ncAdminIn;
    private BufferedReader ncAdminOut;
    private int adminPort = 5000;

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

        // Admin port
        gbc.gridx = 0;
        gbc.gridy = 3;
        panel.add(new JLabel("Port :"), gbc);
        JTextField portField = new JTextField(Integer.toString(adminPort), 15);
        gbc.gridx = 1;
        panel.add(portField, gbc);

        // SSH password for employee machines
        gbc.gridx = 0;
        gbc.gridy = 4;
        panel.add(new JLabel("SSH Password :"), gbc);
        JPasswordField sshPassField = new JPasswordField(15);
        gbc.gridx = 1;
        panel.add(sshPassField, gbc);

        JButton btn = new JButton("Se connecter");
        gbc.gridx = 0;
        gbc.gridy = 5;
        gbc.gridwidth = 2;
        panel.add(btn, gbc);

        btn.addActionListener(e -> {
            try {
                // validate port
                int port;
                try {
                    port = Integer.parseInt(portField.getText().trim());
                } catch (Exception pe) {
                    JOptionPane.showMessageDialog(this, "Port invalide");
                    return;
                }
                if (port < 1 || port > 65535) {
                    JOptionPane.showMessageDialog(this, "Port invalide (1-65535)");
                    return;
                }

                // Set SSH password for employee machines
                String sshPass = new String(sshPassField.getPassword());
                SSHExecutor.setPassword(sshPass);

                // verify admin credentials from DB
                if (!DBHelper.verifyAdmin(login.getText(), new String(mdp.getPassword()))) {
                    JOptionPane.showMessageDialog(this, "Identifiants incorrects");
                    return;
                }
                // store chosen admin port
                this.adminPort = port;
            } catch (Exception ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(this, "Erreur base de données");
                return;
            }

            // proceed to show list
            employes.clear();

            try {
                serveur = new ServeurSocket(this.adminPort, employes, this);
                serveur.start(); // THREAD serveur
            } catch (IOException ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(this, "Erreur serveur");
                return;
            }

            // Start admin netcat process for messaging (netcat-only messaging)
            try {
                ProcessBuilder pb = new ProcessBuilder("nc", "localhost", Integer.toString(this.adminPort));
                ncProcessAdmin = pb.start();
                ncAdminIn = new BufferedWriter(new OutputStreamWriter(ncProcessAdmin.getOutputStream()));
                ncAdminOut = new BufferedReader(new InputStreamReader(ncProcessAdmin.getInputStream()));
                // Optionally send an initial IDENT line for admin connections
                ncAdminIn.write("ADMIN:console\n");
                ncAdminIn.flush();
                // reader: parse server messages in format FROM:<id>:<message> and display in UI
                Thread t = new Thread(() -> {
                    try {
                        String l;
                        while ((l = ncAdminOut.readLine()) != null) {
                            String line = l;
                            if (line.startsWith("FROM:")) {
                                String[] p = line.split(":", 3);
                                if (p.length >= 3) {
                                    int empId = Integer.parseInt(p[1]);
                                    String msg = p[2];
                                    // find the employee name if present in list
                                    String name = "Employe";
                                    for (Employe ee : employes)
                                        if (ee.getId() == empId) {
                                            name = ee.getNom();
                                            break;
                                        }
                                    // create Employe placeholder for UI update
                                    Employe tmp = new Employe(empId, name, null);
                                    final String theMsg = msg;
                                    SwingUtilities.invokeLater(() -> onEmployeeMessage(tmp, theMsg));
                                }
                            }
                        }
                    } catch (IOException ioe) {
                    }
                });
                t.setDaemon(true);
                t.start();
            } catch (IOException ex) {
                // ignore: admin netcat optional
                ex.printStackTrace();
            }

            // Rafraîchit la liste toutes les 1s
            new Timer(1000, ev -> panelListe.rafraichirListe(cardLayout, mainPanel)).start();

            cardLayout.show(mainPanel, "LISTE");
        });

        return panel;
    }

    // Timer pour le rafraîchissement automatique du dashboard
    private javax.swing.Timer dashboardRefreshTimer;

    // ================= DASHBOARD =================
    private JPanel creerPanelDashboard() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));

        JLabel title = new JLabel("Applications en cours", JLabel.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));

        JButton retour = new JButton("← Retour");
        retour.addActionListener(e -> {
            // Arrêter le timer quand on quitte le dashboard
            if (dashboardRefreshTimer != null) {
                dashboardRefreshTimer.stop();
            }
            cardLayout.show(mainPanel, "LISTE");
        });

        JButton refreshBtn = new JButton("🔄 Rafraîchir");
        refreshBtn.addActionListener(e -> {
            if (dashboardEmployeeId > 0) {
                showDashboardForEmployee(dashboardEmployeeId);
            }
        });

        // Checkbox pour auto-refresh
        JCheckBox autoRefresh = new JCheckBox("Auto (10s)", false);
        autoRefresh.addActionListener(e -> {
            if (autoRefresh.isSelected()) {
                // Démarrer le timer (10 secondes)
                if (dashboardRefreshTimer == null) {
                    dashboardRefreshTimer = new javax.swing.Timer(10000, ev -> {
                        if (dashboardEmployeeId > 0) {
                            new Thread(() -> {
                                chargerApplicationsViaSSH(dashboardEmployeeId, DEFAULT_SSH_USER);
                                SwingUtilities.invokeLater(() -> rafraichirDashboard());
                            }).start();
                        }
                    });
                }
                dashboardRefreshTimer.start();
            } else {
                if (dashboardRefreshTimer != null) {
                    dashboardRefreshTimer.stop();
                }
            }
        });

        JPanel top = new JPanel(new BorderLayout());
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT));

        left.add(retour);
        right.add(refreshBtn);
        right.add(autoRefresh);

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
            liste.repaint();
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
        // Données par défaut si SSH échoue
        applications.add(new ApplicationEmploye("(Aucune donnée)", "N/A", "N/A", "N/A"));
    }

    /**
     * Charge les applications réelles via SSH depuis la machine de l'employé.
     * 
     * @param employeeId L'ID de l'employé
     * @param sshUser    Le nom d'utilisateur SSH (par défaut "root")
     */
    private void chargerApplicationsViaSSH(int employeeId, String sshUser) {
        applications.clear();

        try {
            // Récupérer l'IP de l'employé depuis la base de données
            String ip = DBHelper.getEmployeeIp(employeeId);
            if (ip == null || ip.isEmpty()) {
                // Essayer de récupérer l'IP depuis le socket de l'employé connecté
                for (Employe emp : employes) {
                    if (emp.getId() == employeeId && emp.getSocket() != null) {
                        ip = emp.getSocket().getInetAddress().getHostAddress();
                        break;
                    }
                }
            }

            // Pour les connexions locales, utiliser 127.0.0.1
            if (ip != null && (ip.equals("0:0:0:0:0:0:0:1") || ip.equals("::1"))) {
                ip = "127.0.0.1";
            }

            System.out.println("[SSH] Connexion à l'employé " + employeeId + " - IP: " + ip + " - User: " + sshUser);
            System.out
                    .println("[SSH] Mot de passe configuré: " + (SSHExecutor.getPassword().isEmpty() ? "NON" : "OUI"));

            if (ip == null || ip.isEmpty()) {
                applications.add(new ApplicationEmploye("(IP non disponible)", "Erreur", "N/A", "N/A"));
                return;
            }

            // Exécuter la commande SSH pour récupérer les processus
            java.util.List<SSHExecutor.ProcessInfo> processes = SSHExecutor.getRunningProcesses(ip, sshUser);

            for (SSHExecutor.ProcessInfo proc : processes) {
                applications.add(new ApplicationEmploye(proc.name, proc.status, proc.memory, proc.cpu));
            }

            if (applications.isEmpty()) {
                applications.add(new ApplicationEmploye("(Aucun processus)", "N/A", "N/A", "N/A"));
            }

        } catch (Exception ex) {
            ex.printStackTrace();
            applications.add(new ApplicationEmploye("(Erreur SSH: " + ex.getMessage() + ")", "Erreur", "N/A", "N/A"));
        }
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

    // Nom d'utilisateur SSH par défaut pour toutes les machines employés
    private static final String DEFAULT_SSH_USER = System.getProperty("user.name");

    /**
     * Show the dashboard and populate it with the applications reported by the
     * given employee. Utilise SSH pour récupérer les vrais processus.
     */
    public void showDashboardForEmployee(int employeeId) {
        // remember which employee the dashboard is currently showing
        this.dashboardEmployeeId = employeeId;

        // Afficher un message de chargement
        applications.clear();
        applications.add(new ApplicationEmploye("Chargement...", "Veuillez patienter", "", ""));
        cardLayout.show(mainPanel, "DASHBOARD");

        // Charger les applications en arrière-plan via SSH
        new Thread(() -> {
            // Utiliser le nom d'utilisateur par défaut (nom de l'utilisateur courant du
            // système)
            chargerApplicationsViaSSH(employeeId, DEFAULT_SSH_USER);

            // Mettre à jour l'interface sur le thread EDT
            SwingUtilities.invokeLater(() -> {
                // Refresh le dashboard panel
                rafraichirDashboard();
            });
        }).start();
    }

    /**
     * Rafraîchit l'affichage du dashboard avec les applications chargées.
     */
    private void rafraichirDashboard() {
        // Trouver le panneau de liste dans le dashboard et le mettre à jour
        for (Component c : panelDashboard.getComponents()) {
            if (c instanceof JScrollPane) {
                JScrollPane sp = (JScrollPane) c;
                JViewport vp = sp.getViewport();
                Component view = vp.getView();
                if (view instanceof JPanel) {
                    JPanel liste = (JPanel) view;
                    liste.removeAll();

                    for (ApplicationEmploye app : applications) {
                        JPanel row = new JPanel(new GridLayout(1, 5));
                        row.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
                        row.add(new JLabel(app.nom));
                        row.add(new JLabel(app.statut));
                        row.add(new JLabel(app.memoire));
                        row.add(new JLabel(app.cpu));

                        JButton histBtn = new JButton("Voir historique");
                        histBtn.addActionListener(ev -> {
                            if (dashboardEmployeeId > 0) {
                                openAppUsageDialog(dashboardEmployeeId, app.nom);
                            }
                        });
                        row.add(histBtn);
                        liste.add(row);
                    }

                    liste.revalidate();
                    liste.repaint();
                }
            }
        }
    }

    /**
     * Opens a dialog to query aggregated app usage from the DB for the given
     * employee and app name.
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
            JComboBox<String> groupBox = new JComboBox<>(new String[] { "day", "hour" });
            panel.add(groupBox);

            int res = JOptionPane.showConfirmDialog(this, panel, "Requête d'usage d'application",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (res != JOptionPane.OK_OPTION)
                return;

            String app = appField.getText().trim();
            String fromS = fromField.getText().trim();
            String toS = toField.getText().trim();
            String group = (String) groupBox.getSelectedItem();
            try {
                java.sql.Timestamp fromTs = fromS.isEmpty() ? new java.sql.Timestamp(0)
                        : java.sql.Timestamp.valueOf(fromS + " 00:00:00");
                java.sql.Timestamp toTs = toS.isEmpty() ? new java.sql.Timestamp(System.currentTimeMillis())
                        : java.sql.Timestamp.valueOf(toS + " 23:59:59");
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
        AdminChatPanel panel = new AdminChatPanel();

        // connect button: ensure admin netcat is started
        panel.getConnectButton().addActionListener(e -> {
            if (ncProcessAdmin == null) {
                try {
                    ProcessBuilder pb = new ProcessBuilder("nc", "localhost", "5000");
                    ncProcessAdmin = pb.start();
                    ncAdminIn = new BufferedWriter(new OutputStreamWriter(ncProcessAdmin.getOutputStream()));
                    ncAdminOut = new BufferedReader(new InputStreamReader(ncProcessAdmin.getInputStream()));
                    // send IDENT
                    ncAdminIn.write("ADMIN:console\n");
                    ncAdminIn.flush();
                    panel.addSystemMessage("Netcat admin connecté");
                    // reader thread handled at login earlier; keep simple here
                    panel.getConnectButton().setEnabled(false);
                    panel.getDisconnectButton().setEnabled(true);
                } catch (IOException ex) {
                    panel.addSystemMessage("Impossible de démarrer netcat: " + ex.getMessage());
                }
            }
        });

        panel.getDisconnectButton().addActionListener(e -> {
            // stop netcat if running
            try {
                if (ncProcessAdmin != null) {
                    try {
                        ncProcessAdmin.destroy();
                    } catch (Exception ignore) {
                    }
                    ncProcessAdmin = null;
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
            panel.addSystemMessage("Netcat admin déconnecté");
            panel.getDisconnectButton().setEnabled(false);
            panel.getConnectButton().setEnabled(true);
            // stop server if running
            try {
                if (serveur != null) {
                    serveur.stopServer();
                    serveur = null;
                    panel.addSystemMessage("Serveur arrêté");
                }
                // do not clear employees automatically; only stop services
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        });

        // Retour au login button: stop services and go back to login
        panel.getBackToLoginButton().addActionListener(e -> {
            try {
                if (ncProcessAdmin != null) {
                    try {
                        ncProcessAdmin.destroy();
                    } catch (Exception ignore) {
                    }
                    ncProcessAdmin = null;
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
            try {
                if (serveur != null) {
                    serveur.stopServer();
                    serveur = null;
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
            // show login screen
            cardLayout.show(mainPanel, "LOGIN");
        });

        // send button: reuse envoyerMessage behavior
        panel.getSendButton().addActionListener(e -> {
            JTextField mf = panel.getMessageField();
            // temporary JTextArea to match signature
            JTextArea fakeZone = new JTextArea();
            envoyerMessage(fakeZone, mf);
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

        // netcat console removed: messaging is shown directly in the main chat UI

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

        final int[] idHolder = new int[] { currentChatEmploye.getId() };

        // update history and UI: format like "Admin <timestamp>\n<message>\n\n"
        int id = idHolder[0];
        String tsAdmin = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date());
        String headerAdmin = "Admin " + tsAdmin + "\n";
        chatHistories.computeIfAbsent(id, k -> new StringBuilder()).append(headerAdmin).append(text).append("\n\n");
        zoneChat.setText(chatHistories.get(id).toString());
        zoneChat.setCaretPosition(zoneChat.getDocument().getLength());
        messageField.setText("");

        // Persist admin message and send it
        new Thread(() -> {
            try {
                // ensure DB id exists
                if (idHolder[0] <= 0 || !DBHelper.employeeExists(idHolder[0])) {
                    int ensured = DBHelper.ensureEmployeeExists(currentChatEmploye.getNom(),
                            currentChatEmploye.getSocket() == null ? ""
                                    : currentChatEmploye.getSocket().getInetAddress().getHostAddress());
                    if (ensured > 0) {
                        idHolder[0] = ensured;
                        currentChatEmploye.setId(ensured);
                    }
                }

                // If this is a command, send raw and do not persist as a normal admin message
                if (text.startsWith("/cmd ")) {
                    String cmd = text.substring(5);
                    envoyerVersSocketRaw(currentChatEmploye, cmd);
                    return;
                }

                // Prefer admin netcat channel if available — server will persist the message
                try {
                    if (ncAdminIn != null) {
                        ncAdminIn.write("TO:" + idHolder[0] + ":" + text + "\n");
                        ncAdminIn.flush();
                        return;
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                }

                // fallback: persist locally and send directly to employee socket
                if (idHolder[0] > 0) {
                    DBHelper.saveMessage(idHolder[0], text, true);
                } else {
                    System.err.println("Impossible d'enregistrer le message admin: employee DB id inconnu pour "
                            + currentChatEmploye.getNom());
                }

                envoyerVersSocket(currentChatEmploye, text);
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }).start();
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

    // send raw text (no ADMIN: prefix) so client can execute it as a command
    private void envoyerVersSocketRaw(Employe emp, String text) {
        try {
            if (emp.getSocket() != null && !emp.getSocket().isClosed()) {
                PrintWriter out = new PrintWriter(emp.getSocket().getOutputStream(), true);
                out.println(text);
            }
        } catch (Exception e) {
            System.err.println("Erreur envoi commande à " + emp.getId());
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
        // Format: "<EmployeeName> <timestamp>\n<message>\n"
        String ts = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date());
        String header = emp.getNom() + " " + ts + "\n";
        chatHistories.computeIfAbsent(id, k -> new StringBuilder())
                .append(header).append(message).append("\n\n");

        // bring chat to front and update UI so admin sees incoming messages immediately
        SwingUtilities.invokeLater(() -> {
            // if not currently chatting with this employee, open chat
            if (currentChatEmploye == null || currentChatEmploye.getId() != id) {
                // find employe in list and set as current
                for (Employe e : employes) {
                    if (e.getId() == id) {
                        currentChatEmploye = e;
                        break;
                    }
                }
                // load history into chat area
                openChatFor(currentChatEmploye);
            }
            // update the text area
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
            cardLayout.show(mainPanel, "CHAT_EMPLOYEE");
        });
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
