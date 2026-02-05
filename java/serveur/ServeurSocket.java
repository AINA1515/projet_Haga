package serveur;

import java.io.BufferedReader; 
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.io.PrintWriter;
import java.util.concurrent.atomic.AtomicInteger;
import employe.Employe;
import application.*;

public class ServeurSocket extends Thread {

    private ServerSocket serverSocket;
    private List<Employe> employes;
    private ApplicationPrincipale parent;
    // writers for active admin message connections
    private List<PrintWriter> adminWriters = Collections.synchronizedList(new ArrayList<>());
    // writers for employee message (netcat) connections keyed by employee id
    private Map<Integer, PrintWriter> msgWriters = new java.util.concurrent.ConcurrentHashMap<>();
    private static final AtomicInteger idCounter = new AtomicInteger(1);

    public ServeurSocket() {
        // Constructeur par défaut
    }

    public ServeurSocket(ServerSocket serverSocket) {
        this.serverSocket = serverSocket;
    }

    public ServeurSocket(List<Employe> employes) {
        this.employes = employes;
    }

    public ServeurSocket(int port, List<Employe> employes, ApplicationPrincipale parent) throws IOException {
        this.serverSocket = new ServerSocket(port);
        this.employes = employes;
        this.parent = parent;
    }

    public ServeurSocket(ServerSocket serverSocket, List<Employe> employes) {
        this.serverSocket = serverSocket;
        this.employes = employes;
    }

    public ServerSocket getServerSocket() {
        return serverSocket;
    }

    public void setServerSocket(ServerSocket serverSocket) {
        this.serverSocket = serverSocket;
    }

    public List<Employe> getEmployes() {
        return employes;
    }

    public void setEmployes(List<Employe> employes) {
        this.employes = employes;
    }

    public ServeurSocket(int port, List<Employe> employes) throws IOException {
        this.serverSocket = new ServerSocket(port);
        this.employes = employes;
    }

    /**
     * Stop the server socket and cleanup resources.
     */
    public void stopServer() {
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        // clear writers
        try {
            synchronized (adminWriters) { adminWriters.clear(); }
            msgWriters.clear();
        } catch (Exception ignore) {}
    }

    @Override
    public void run() {
        while (true) {
            try {
                Socket socket = serverSocket.accept();
                handleConnection(socket);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private void handleConnection(Socket socket) {
        try {
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            java.io.PrintWriter out = new java.io.PrintWriter(socket.getOutputStream(), true);

            String firstLine = in.readLine();
            String clientIp = socket.getInetAddress().getHostAddress();
            
            System.out.println("[CONNEXION] IP: " + clientIp + " - Reçu: '" + firstLine + "'");
            
            if (firstLine == null) {
                socket.close();
                return;
            }

            // AUTH: client authentication request (no direct DB access from client)
            if (firstLine.startsWith("AUTH:")) {
                handleAuthRequest(socket, out, firstLine);
            }
            // ADMIN or raw admin TO connection (no auth required for TO:)
            else if (firstLine.startsWith("ADMIN:") || firstLine.startsWith("TO:")) {
                // delegate to admin handler
                handleAdminConnection(socket, in, out, firstLine);
            } else if (firstLine.startsWith("MSG:")) {
                handleMessageChannel(socket, in, out, firstLine, clientIp);
            } else {
                handleEmployeeControlConnection(socket, in, out, firstLine, clientIp);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Delegation to handler classes
    private void handleAdminConnection(Socket socket, BufferedReader in, java.io.PrintWriter out, String firstLine) {
        AdminConnectionHandler handler = new AdminConnectionHandler(socket, in, out, adminWriters, msgWriters, employes, parent);
        new Thread(handler).start();
    }

    public java.util.List<PrintWriter> getAdminWriters() {
        return adminWriters;
    }

    public Map<Integer, PrintWriter> getMsgWriters() {
        return msgWriters;
    }

    public List<Employe> getEmployesList() {
        return employes;
    }

    public ApplicationPrincipale getParent() {
        return parent;
    }

    public static int getAndIncrementIdCounter() {
        return idCounter.getAndIncrement();
    }

    private void handleMessageChannel(Socket socket, BufferedReader in, java.io.PrintWriter out, String firstLine, String clientIp) {
        // Delegate to MessageChannelHandler
        MessageChannelHandler handler = new MessageChannelHandler(socket, in, out, msgWriters, employes, parent, adminWriters, firstLine, clientIp);
        new Thread(handler).start();
    }
    private void handleEmployeeControlConnection(Socket socket, BufferedReader in, java.io.PrintWriter out, String firstLine, String clientIp) {
        EmployeeControlHandler handler = new EmployeeControlHandler(socket, in, out, employes, parent, firstLine, clientIp);
        new Thread(handler).start();
    }

    /**
     * Handle AUTH: request from client for login verification.
     * Format: AUTH:id:nom:prenom
     * Response: AUTH_OK:nom or AUTH_FAIL:message
     */
    private void handleAuthRequest(Socket socket, java.io.PrintWriter out, String firstLine) {
        try {
            // Parse AUTH:id:nom:prenom
            String data = firstLine.substring(5); // remove "AUTH:"
            String[] parts = data.split(":", 3);
            if (parts.length < 3) {
                out.println("AUTH_FAIL:Format invalide");
                socket.close();
                return;
            }
            int id;
            try {
                id = Integer.parseInt(parts[0].trim());
            } catch (NumberFormatException e) {
                out.println("AUTH_FAIL:ID invalide");
                socket.close();
                return;
            }
            String nom = parts[1].trim();
            String prenom = parts[2].trim();

            System.out.println("[AUTH] Tentative login - ID: " + id + ", Nom: '" + nom + "', Prenom: '" + prenom + "'");
            System.out.println("[AUTH] IP client: " + socket.getInetAddress().getHostAddress());

            // Verify in database (server has localhost access to MySQL)
            boolean ok = false;
            try {
                ok = db.DBHelper.verifyEmployeeNomPrenomId(id, nom, prenom);
            } catch (Exception dbEx) {
                System.out.println("[AUTH] Erreur BDD: " + dbEx.getMessage());
                dbEx.printStackTrace();
            }
            System.out.println("[AUTH] Résultat vérification: " + ok);
            if (ok) {
                String dbName = db.DBHelper.getEmployeeName(id);
                if (dbName == null || dbName.isEmpty()) dbName = nom;
                String response = "AUTH_OK:" + dbName;
                System.out.println("[AUTH] Envoi réponse: " + response);
                out.println(response);
                out.flush();
                System.out.println("[AUTH] Réponse envoyée, fermeture socket");
            } else {
                String response = "AUTH_FAIL:Identifiants incorrects";
                System.out.println("[AUTH] Envoi réponse: " + response);
                out.println(response);
                out.flush();
            }
            socket.close();
        } catch (Exception e) {
            e.printStackTrace();
            try {
                out.println("AUTH_FAIL:Erreur serveur");
                out.flush();
                socket.close();
            } catch (Exception ignore) {}
        }
    }
}