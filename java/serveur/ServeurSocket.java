package serveur;

import java.io.BufferedReader; // Remplacez java.awt.List par java.util.List
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import employe.Employe;
import db.DBHelper;
import application.*;

public class ServeurSocket extends Thread {

    private ServerSocket serverSocket;
    private List<Employe> employes;
    private ApplicationPrincipale parent;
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

    @Override
    public void run() {
        while (true) {
            try {
                Socket socket = serverSocket.accept();

        BufferedReader in = new BufferedReader(
            new InputStreamReader(socket.getInputStream()));

        String firstLine = in.readLine(); // initial line
        String nomEmploye = firstLine;
        String clientIp = socket.getInetAddress().getHostAddress();

        int dbId = 0;
        int id = idCounter.getAndIncrement();

        if (firstLine != null && firstLine.startsWith("ID:")) {
            // expected format: ID:<id>:<name>
            try {
                String[] parts = firstLine.split(":", 3);
                if (parts.length >= 2) {
                    int sentId = Integer.parseInt(parts[1]);
                    // check in DB
                    try {
                        if (DBHelper.employeeExists(sentId)) {
                            dbId = sentId;
                            id = dbId;
                        }
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                }
                if (parts.length == 3) {
                    nomEmploye = parts[2];
                }
            } catch (Exception ex) {
                // malformed, fallback to default
                nomEmploye = firstLine;
            }
        } else {
            // fallback: previous behavior (ensure by name+ip)
            try {
                dbId = DBHelper.ensureEmployeeExists(nomEmploye, clientIp);
                if (dbId > 0) id = dbId;
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }

        Employe emp = new Employe(id, nomEmploye, socket);

                employes.add(emp);

                System.out.println("Employé connecté : " + nomEmploye + " (id=" + id + ")");

                // start a per-client reader thread to handle incoming messages
                BufferedReader readerForClient = in;
                new Thread(() -> {
                    try {
                        String line;
                        while ((line = readerForClient.readLine()) != null) {
                            if (line.trim().isEmpty()) continue;

                            // Ensure we have a DB id for this employee before saving
                            int dbIdForMessage = emp.getId();
                            try {
                                if (dbIdForMessage <= 0 || !DBHelper.employeeExists(dbIdForMessage)) {
                                    // try to ensure by name+ip (may insert)
                                    int ensured = DBHelper.ensureEmployeeExists(emp.getNom(), socket.getInetAddress().getHostAddress());
                                    if (ensured > 0) {
                                        dbIdForMessage = ensured;
                                        emp.setId(ensured);
                                    }
                                }
                            } catch (Exception ex) {
                                ex.printStackTrace();
                            }

                            if (dbIdForMessage > 0) {
                                try {
                                    DBHelper.saveMessage(dbIdForMessage, line, false);
                                } catch (Exception ex) {
                                    ex.printStackTrace();
                                    System.err.println("Erreur sauvegarde DB pour employee id=" + dbIdForMessage + ": " + ex.getMessage());
                                    // notify UI if available so we can show a visible indicator
                                    if (parent != null) {
                                        parent.notifyDBSaveFailure(emp, ex.getMessage());
                                    }
                                }
                            } else {
                                // can't save because no valid DB id — log and continue
                                System.err.println("Impossible d'enregistrer le message, employee DB id inconnu pour " + emp.getNom());
                                if (parent != null) {
                                    parent.notifyDBSaveFailure(emp, "Employee DB id inconnu");
                                }
                            }

                            // If this is an application report, handle specially: format expected
                            // APP:<nomApp>:<statut>:<memoire>:<cpu>
                            if (line.startsWith("APP:") && parent != null) {
                                // parse the APP payload and persist
                                try {
                                    String payload = line.substring(4);
                                    String[] parts = payload.split(":", 4);
                                    if (parts.length >= 4) {
                                        String nomApp = parts[0];
                                        String statut = parts[1];
                                        String mem = parts[2];
                                        String cpu = parts[3];
                                        Integer memMb = null;
                                        Double cpuPct = null;
                                        try {
                                            // try to extract numeric memory in MB if provided like "520 MB"
                                            if (mem != null && !mem.isEmpty()) {
                                                String digits = mem.replaceAll("[^0-9]", "");
                                                if (!digits.isEmpty()) memMb = Integer.parseInt(digits);
                                            }
                                        } catch (Exception ignore) {}
                                        try {
                                            if (cpu != null && !cpu.isEmpty()) {
                                                String digits = cpu.replaceAll("[^0-9.,]", "").replace(',', '.');
                                                if (!digits.isEmpty()) cpuPct = Double.parseDouble(digits);
                                            }
                                        } catch (Exception ignore) {}
                                        // persist
                                        try {
                                            if (emp.getId() > 0) {
                                                db.DBHelper.saveAppReport(emp.getId(), nomApp, statut, memMb, cpuPct);
                                            }
                                        } catch (Exception ex) {
                                            ex.printStackTrace();
                                            if (parent != null) parent.notifyDBSaveFailure(emp, ex.getMessage());
                                        }
                                    }
                                } catch (Exception ex) {
                                    ex.printStackTrace();
                                }
                                // notify UI as well
                                parent.onEmployeeAppReport(emp, line);
                            } else {
                                // Notify UI (if present) as a chat/message
                                if (parent != null) {
                                    parent.onEmployeeMessage(emp, line);
                                }
                            }
                        }
                    } catch (IOException io) {
                        // client disconnected
                    } finally {
                        try {
                            socket.close();
                        } catch (Exception ex) {
                        }
                        // remove from list
                        employes.remove(emp);
                        System.out.println("Employé déconnecté : " + emp.getNom() + " (id=" + emp.getId() + ")");
                    }
                }).start();

            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}