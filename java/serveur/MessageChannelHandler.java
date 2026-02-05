package serveur;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.List;
import java.util.Map;

import employe.Employe;

public class MessageChannelHandler implements Runnable {
    private final Socket socket;
    private final BufferedReader in;
    private final PrintWriter out;
    private final Map<Integer, PrintWriter> msgWriters;
    private final List<Employe> employes;
    private final application.ApplicationPrincipale parent;
    private final java.util.List<PrintWriter> adminWriters;
    private final String firstLine;
    private final String clientIp;

    public MessageChannelHandler(Socket socket, BufferedReader in, PrintWriter out,
            Map<Integer, PrintWriter> msgWriters, List<Employe> employes,
            application.ApplicationPrincipale parent, java.util.List<PrintWriter> adminWriters,
            String firstLine, String clientIp) {
        this.socket = socket;
        this.in = in;
        this.out = out;
        this.msgWriters = msgWriters;
        this.employes = employes;
        this.parent = parent;
        this.adminWriters = adminWriters;
        this.firstLine = firstLine;
        this.clientIp = clientIp;
    }

    @Override
    public void run() {
        try {
            String[] parts = firstLine.split(":", 3);
            int sentId = 0;
            String name = "";
            if (parts.length >= 2)
                sentId = Integer.parseInt(parts[1]);
            if (parts.length == 3)
                name = parts[2];
            final int empId = sentId;
            final String empName = name;
            msgWriters.put(empId, out);

            final Employe[] sharedHolder = new Employe[1];
            synchronized (employes) {
                for (Employe e : employes) {
                    if (e.getId() == empId && empId != 0) {
                        sharedHolder[0] = e;
                        break;
                    }
                }
                if (sharedHolder[0] == null) {
                    for (Employe e : employes) {
                        if (e.getNom() != null && !e.getNom().isEmpty() && e.getNom().equals(empName)) {
                            sharedHolder[0] = e;
                            break;
                        }
                    }
                }
                if (sharedHolder[0] == null) {
                    sharedHolder[0] = new Employe(empId,
                            empName == null || empName.isEmpty() ? ("emp" + empId) : empName, null);
                    employes.add(sharedHolder[0]);
                } else {
                    if ((sharedHolder[0].getNom() == null || sharedHolder[0].getNom().isEmpty())
                            && empName != null && !empName.isEmpty()) {
                        sharedHolder[0].setNom(empName);
                    }
                }
            }

            try {
                int ensured = db.DBHelper.ensureEmployeeExists(sharedHolder[0].getNom(), clientIp);
                if (ensured > 0 && ensured != sharedHolder[0].getId()) {
                    int oldId = sharedHolder[0].getId();
                    sharedHolder[0].setId(ensured);
                    if (oldId != 0) {
                        PrintWriter prev = msgWriters.remove(oldId);
                        if (prev != null)
                            msgWriters.put(ensured, prev);
                    } else {
                        msgWriters.remove(0);
                        msgWriters.put(ensured, out);
                    }
                } else if (ensured > 0) {
                    msgWriters.put(ensured, out);
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }

            // start reader thread
            new Thread(() -> {
                try {
                    String l;
                    while ((l = in.readLine()) != null) {
                        if (l.trim().isEmpty())
                            continue;
                        int dbIdForMessage = sharedHolder[0].getId();
                        try {
                            if (dbIdForMessage <= 0) {
                                int ensured = db.DBHelper.ensureEmployeeExists(sharedHolder[0].getNom(), clientIp);
                                if (ensured > 0) {
                                    dbIdForMessage = ensured;
                                    sharedHolder[0].setId(ensured);
                                    msgWriters.remove(empId);
                                    msgWriters.put(ensured, out);
                                }
                            }
                        } catch (Exception ex) {
                            ex.printStackTrace();
                        }

                        if (dbIdForMessage > 0) {
                            try {
                                db.DBHelper.saveMessage(dbIdForMessage, l, false);
                            } catch (Exception ex) {
                                ex.printStackTrace();
                            }
                        } else {
                            System.err.println("Cannot persist message: unknown employee id for name="
                                    + sharedHolder[0].getNom());
                        }

                        synchronized (adminWriters) {
                            if (adminWriters.isEmpty()) {
                                if (parent != null)
                                    parent.onEmployeeMessage(sharedHolder[0], l);
                            } else {
                                for (PrintWriter aw : adminWriters)
                                    aw.println("FROM:" + dbIdForMessage + ":" + l);
                            }
                        }
                    }
                } catch (IOException ioe) {
                } finally {
                    try {
                        socket.close();
                    } catch (Exception ignore) {
                    }
                    msgWriters.remove(empId);
                }
            }).start();

        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }
}
