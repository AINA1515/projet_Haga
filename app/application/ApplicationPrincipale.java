package app.application;

import java.awt.*;
import java.io.IOException;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.util.ArrayList;
import java.util.List;
import app.employe.Employe;
import app.serveur.ServeurSocket;

public class ApplicationPrincipale extends JFrame {
    private ServeurSocket serveur;
    private CardLayout cardLayout;
    private JPanel mainPanel;

    private List<Employe> employes = new ArrayList<>();
    private List<ApplicationEmploye> applications = new ArrayList<>();

    private JPanel panelLogin;
    private JPanelListeEmployes panelListe;
    private JPanel panelDashboard;
    private JPanel panelChatAdmin;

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
        panelListe = new JPanelListeEmployes(cardLayout, mainPanel, employes);
        panelDashboard = creerPanelDashboard();
        panelChatAdmin = creerPanelChatAdmin();

        mainPanel.add(panelLogin, "LOGIN");
        mainPanel.add(panelListe, "LISTE");
        mainPanel.add(panelDashboard, "DASHBOARD");
        mainPanel.add(panelChatAdmin, "CHAT_ADMIN");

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
            if ("admin".equals(login.getText()) &&
                    "admin".equals(new String(mdp.getPassword()))) {

                employes.clear();

                boolean serveurOk = false;
                try {
                    serveur = new ServeurSocket(5000, employes);
                    serveur.start(); // THREAD serveur
                    serveurOk = true;
                } catch (IOException ex) {
                    // Si le port est déjà utilisé, on poursuit sans démarrer le serveur
                    String msg = ex.getMessage() == null ? "" : ex.getMessage().toLowerCase();
                    if (ex instanceof java.net.BindException || msg.contains("address already in use")
                            || msg.contains("adresse déjà utilisée")) {
                        JOptionPane.showMessageDialog(this,
                                "Le port 5000 est déjà utilisé — l'interface s'affiche quand même.");
                    } else {
                        ex.printStackTrace();
                        JOptionPane.showMessageDialog(this, "Erreur serveur: " + ex.getMessage());
                        return;
                    }
                }

                // Rafraîchit la liste toutes les 1s (même si le serveur n'a pas démarré)
                new Timer(1000, ev -> panelListe.rafraichirListe(cardLayout, mainPanel)).start();

                // Affiche la liste
                panelListe.rafraichirListe(cardLayout, mainPanel);
                cardLayout.show(mainPanel, "LISTE");

            } else {
                JOptionPane.showMessageDialog(this, "Identifiants incorrects");
            }
        });

        return panel;
    }

    // private void initialiserEmployes() {
    // employes.clear();
    // employes.add(new Employe("Jean Dupont", 30, "Développeur Java"));
    // employes.add(new Employe("Marie Curie", 28, "Designer UX"));
    // employes.add(new Employe("Paul Martin", 35, "Chef de projet"));
    // }

    // ================= DASHBOARD =================
    private JPanel creerPanelDashboard() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));

        JLabel title = new JLabel("Applications en cours", JLabel.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 22));

        JButton retour = new JButton("← Retour");
        retour.addActionListener(e -> cardLayout.show(mainPanel, "LISTE"));

        JButton chatAdmin = new JButton("💬 Discuter avec l'admin");
        chatAdmin.addActionListener(e -> cardLayout.show(mainPanel, "CHAT_ADMIN"));

        JPanel top = new JPanel(new BorderLayout());
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT));

        left.add(retour);
        right.add(chatAdmin);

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

                JPanel row = new JPanel(new GridLayout(1, 4));
                row.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));
                row.add(new JLabel(app.nom));
                row.add(new JLabel(app.statut));
                row.add(new JLabel(app.memoire));
                row.add(new JLabel(app.cpu));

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

    public ServeurSocket getServeur() {
        return serveur;
    }

    public void setServeur(ServeurSocket serveur) {
        this.serveur = serveur;
    }
}
