package client;

import javax.swing.*;
import java.awt.*;

public class ClientMainApp extends JFrame {

    private LoginPanel loginPanel;
    private MainPanel mainPanel;
    private String employeeName = "";
    private ClientAgent agent;
    private int employeeId = 0;

    public ClientMainApp() {
        setTitle("Messagerie Employé");
        setSize(400, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new CardLayout());

        loginPanel = new LoginPanel(e -> doLogin());
        mainPanel = new MainPanel();

        // load saved host/port if present
        try {
            java.util.Properties props = new java.util.Properties();
            java.nio.file.Path p = java.nio.file.Paths.get(System.getProperty("user.home"), ".projet_haga.properties");
            if (java.nio.file.Files.exists(p)) {
                try (java.io.InputStream is = java.nio.file.Files.newInputStream(p)) {
                    props.load(is);
                }
                String h = props.getProperty("admin.host");
                String portS = props.getProperty("admin.port");
                if (h != null)
                    loginPanel.setAdminHost(h);
                if (portS != null) {
                    try {
                        loginPanel.setAdminPort(Integer.parseInt(portS));
                    } catch (Exception ignore) {
                    }
                }
            }
        } catch (Exception ex) {
            /* ignore load errors */ }

        add(loginPanel, "Login");
        add(mainPanel, "Main");

        showLogin();
        setVisible(true);
    }

    private void doLogin() {
        String username = loginPanel.getUsername();
        String prenom = loginPanel.getPrenom();
        String host = loginPanel.getAdminHost();
        int port = loginPanel.getAdminPort();
        // Validate required fields before any DB call
        if (username == null || username.trim().isEmpty()) {
            loginPanel.setError("Veuillez saisir le nom (Nom)");
            return;
        }
        if (prenom == null || prenom.trim().isEmpty()) {
            loginPanel.setError("Veuillez saisir le prénom (mot de passe)");
            return;
        }
        int id = loginPanel.getId();
        if (id <= 0) {
            loginPanel.setError("Veuillez saisir un ID numérique valide");
            return;
        }
        if (host == null || host.trim().isEmpty()) {
            loginPanel.setError("Veuillez préciser l'hôte du serveur admin");
            return;
        }
        if (port < 1 || port > 65535) {
            loginPanel.setError("Port invalide (1-65535)");
            return;
        }

        // Send authentication request to server (server verifies in DB)
        try {
            System.out.println("[CLIENT] Connexion à " + host + ":" + port);
            java.net.Socket authSocket = new java.net.Socket();
            authSocket.connect(new java.net.InetSocketAddress(host, port), 5000); // 5s timeout connexion
            authSocket.setSoTimeout(10000); // 10s timeout lecture
            
            java.io.PrintWriter out = new java.io.PrintWriter(authSocket.getOutputStream(), true);
            java.io.BufferedReader in = new java.io.BufferedReader(
                    new java.io.InputStreamReader(authSocket.getInputStream()));

            // Send AUTH:id:nom:prenom
            String authMsg = "AUTH:" + id + ":" + username + ":" + prenom;
            System.out.println("[CLIENT] Envoi: " + authMsg);
            out.println(authMsg);
            out.flush();

            // Read response
            System.out.println("[CLIENT] Attente réponse...");
            String response = in.readLine();
            System.out.println("[CLIENT] Réponse reçue: '" + response + "'");
            authSocket.close();

            if (response != null && response.startsWith("AUTH_OK:")) {
                this.employeeId = id;
                employeeName = response.substring(8); // Get name after "AUTH_OK:"
                if (employeeName.isEmpty())
                    employeeName = username;
                showMainInterface();
                return;
            } else if (response != null && response.startsWith("AUTH_FAIL:")) {
                String errorMsg = response.substring(10);
                loginPanel.setError(errorMsg);
                return;
            } else {
                loginPanel.setError("Réponse serveur invalide: " + response);
                return;
            }
        } catch (java.net.ConnectException ex) {
            loginPanel.setError("Connexion refusée - serveur non disponible");
            return;
        } catch (java.net.SocketTimeoutException ex) {
            loginPanel.setError("Délai de connexion dépassé");
            return;
        } catch (Exception ex) {
            ex.printStackTrace();
            loginPanel.setError("Erreur: " + ex.getMessage());
            return;
        }
    }

    private void showLogin() {
        ((CardLayout) getContentPane().getLayout()).show(getContentPane(), "Login");
    }

    private void showMainInterface() {
        setTitle("Messagerie - " + employeeName + " (id:" + employeeId + ")");
        mainPanel.addSystemMessage("Connecté en tant que " + employeeName + " (id:" + employeeId + ")");
        ((CardLayout) getContentPane().getLayout()).show(getContentPane(), "Main");

        // Action bouton envoyer message
        mainPanel.getSendButton().addActionListener(e -> sendMessage());
        mainPanel.getMessageField().addActionListener(e -> sendMessage());

        // Action bouton connecter agent — start client agent using netcat-only for
        // messaging
        mainPanel.getConnectButton().addActionListener(e -> {
            try {
                int empId = this.employeeId;
                String host = loginPanel.getAdminHost();
                int port = loginPanel.getAdminPort();
                // Test connectivity to admin host:port
                try (java.net.Socket test = new java.net.Socket()) {
                    test.connect(new java.net.InetSocketAddress(host, port), 2000);
                }
                agent = new ClientAgent(host, port, mainPanel, empId, employeeName, true, port);
                agent.start();
                // save preferences
                try {
                    java.util.Properties props = new java.util.Properties();
                    props.setProperty("admin.host", host);
                    props.setProperty("admin.port", Integer.toString(port));
                    java.nio.file.Path p = java.nio.file.Paths.get(System.getProperty("user.home"),
                            ".projet_haga.properties");
                    try (java.io.OutputStream os = java.nio.file.Files.newOutputStream(p)) {
                        props.store(os, "projet_haga prefs");
                    }
                } catch (Exception ex) {
                    /* ignore */ }
                mainPanel.getConnectButton().setEnabled(false);
                mainPanel.getDisconnectButton().setEnabled(true);
            } catch (Exception ex) {
                // specific connectivity error message
                String msg = ex.getMessage();
                if (ex instanceof java.net.ConnectException) {
                    mainPanel.addSystemMessage(
                            "Connexion refusée : le serveur n\u2019est pas disponible sur le port spécifié.");
                } else if (ex instanceof java.net.SocketTimeoutException) {
                    mainPanel.addSystemMessage("Délai de connexion dépassé : impossible de joindre le serveur.");
                } else {
                    mainPanel.addSystemMessage("Impossible de démarrer l'agent: " + msg);
                }
                ex.printStackTrace();
            }
        });

        // Disconnect button
        mainPanel.getDisconnectButton().addActionListener(e -> {
            if (agent != null) {
                agent.stop();
                agent = null;
            }
            mainPanel.getDisconnectButton().setEnabled(false);
            mainPanel.getConnectButton().setEnabled(true);
            // do not navigate back automatically here; user can use Retour au login
        });

        // Back to login button — stop agent and show login
        mainPanel.getBackToLoginButton().addActionListener(e -> {
            if (agent != null) {
                agent.stop();
                agent = null;
            }
            mainPanel.getDisconnectButton().setEnabled(false);
            mainPanel.getConnectButton().setEnabled(true);
            showLogin();
            setTitle("Messagerie Employé");
        });
    }

    private void sendMessage() {
        String text = mainPanel.getMessageField().getText().trim();
        if (!text.isEmpty()) {
            mainPanel.addMessageBubble(text, true);
            mainPanel.getMessageField().setText("");
            if (agent != null)
                agent.sendText(text);
        }
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getLookAndFeel());
        } catch (Exception ignored) {
        }

        SwingUtilities.invokeLater(ClientMainApp::new);
    }
}
