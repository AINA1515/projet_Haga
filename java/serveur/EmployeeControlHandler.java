package serveur;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.List;

import employe.Employe;

public class EmployeeControlHandler implements Runnable {
    private final Socket socket;
    private final BufferedReader in;
    private final PrintWriter out;
    private final List<Employe> employes;
    private final application.ApplicationPrincipale parent;
    private final String firstLine;
    private final String clientIp;

    public EmployeeControlHandler(Socket socket, BufferedReader in, PrintWriter out, List<Employe> employes,
            application.ApplicationPrincipale parent, String firstLine, String clientIp) {
        this.socket = socket;
        this.in = in;
        this.out = out;
        this.employes = employes;
        this.parent = parent;
        this.firstLine = firstLine;
        this.clientIp = clientIp;
    }

    @Override
    public void run() {
        // fallback: treat as control/command employee connection (ID: or name)
        String nomEmploye = firstLine;
        int dbId = 0;
        int id = serveur.ServeurSocket.getAndIncrementIdCounter();

        if (firstLine.startsWith("ID:")) {
            try {
                String[] parts = firstLine.split(":", 3);
                if (parts.length >= 2) {
                    int sentId = Integer.parseInt(parts[1]);
                    try {
                        if (db.DBHelper.employeeExists(sentId)) {
                            dbId = sentId;
                            id = dbId;
                        }
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                }
                if (parts.length == 3)
                    nomEmploye = parts[2];
            } catch (Exception ex) {
                nomEmploye = firstLine;
            }
        } else {
            try {
                dbId = db.DBHelper.ensureEmployeeExists(nomEmploye, clientIp);
                if (dbId > 0)
                    id = dbId;
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }

        Employe empObj = new Employe(id, nomEmploye, socket);
        final Employe[] empHolder = new Employe[] { empObj };
        synchronized (employes) {
            boolean exists = false;
            for (Employe ee : employes) {
                if (ee.getId() == empHolder[0].getId()) {
                    ee.setSocket(socket);
                    empHolder[0] = ee;
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                employes.add(empHolder[0]);
            }
        }
        System.out.println("Employé connecté : " + nomEmploye + " (id=" + id + ")");

        try {
            int histId = empHolder[0].getId();
            if (histId <= 0) {
                histId = db.DBHelper.ensureEmployeeExists(empHolder[0].getNom(), socket.getInetAddress().getHostAddress());
                if (histId > 0)
                    empHolder[0].setId(histId);
            }
            if (histId > 0) {
                try {
                    java.util.List<String> rows = db.DBHelper.loadMessages(histId);
                    java.io.PrintWriter pw = new java.io.PrintWriter(socket.getOutputStream(), true);
                    for (String r : rows) {
                        pw.println("HIST:" + r);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }

        BufferedReader readerForClient = in;
        new Thread(() -> {
            try {
                String line;
                while ((line = readerForClient.readLine()) != null) {
                    if (line.trim().isEmpty())
                        continue;
                    int dbIdForMessage = empHolder[0].getId();
                    try {
                        if (dbIdForMessage <= 0 || !db.DBHelper.employeeExists(dbIdForMessage)) {
                            int ensured = db.DBHelper.ensureEmployeeExists(empHolder[0].getNom(), socket.getInetAddress().getHostAddress());
                            if (ensured > 0) {
                                dbIdForMessage = ensured;
                                empHolder[0].setId(ensured);
                            }
                        }
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }

                    if (dbIdForMessage > 0) {
                        try {
                            db.DBHelper.saveMessage(dbIdForMessage, line, false);
                        } catch (Exception ex) {
                            ex.printStackTrace();
                            if (parent != null)
                                parent.notifyDBSaveFailure(empHolder[0], ex.getMessage());
                        }
                    } else {
                        System.err.println("Impossible d'enregistrer le message, employee DB id inconnu pour "
                                + empHolder[0].getNom());
                        if (parent != null)
                            parent.notifyDBSaveFailure(empHolder[0], "Employee DB id inconnu");
                    }

                    if (line.startsWith("APP:") && parent != null) {
                        parent.onEmployeeAppReport(empHolder[0], line);
                    } else {
                        if (parent != null)
                            parent.onEmployeeMessage(empHolder[0], line);
                    }
                }
            } catch (IOException io) {
            } finally {
                try {
                    socket.close();
                } catch (Exception ex) {
                }
                employes.remove(empHolder[0]);
                System.out.println(
                        "Employé déconnecté : " + empHolder[0].getNom() + " (id=" + empHolder[0].getId() + ")");
            }
        }).start();
    }
}
