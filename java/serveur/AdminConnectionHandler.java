package serveur;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.List;
import java.util.Map;

import application.ApplicationPrincipale;
import employe.Employe;

public class AdminConnectionHandler implements Runnable {
    private final Socket socket;
    private final BufferedReader in;
    private final PrintWriter out;
    private final List<PrintWriter> adminWriters;
    private final Map<Integer, PrintWriter> msgWriters;
    private final List<Employe> employes;
    private final ApplicationPrincipale parent;

    public AdminConnectionHandler(Socket socket, BufferedReader in, PrintWriter out,
            List<PrintWriter> adminWriters, Map<Integer, PrintWriter> msgWriters,
            List<Employe> employes, ApplicationPrincipale parent) {
        this.socket = socket;
        this.in = in;
        this.out = out;
        this.adminWriters = adminWriters;
        this.msgWriters = msgWriters;
        this.employes = employes;
        this.parent = parent;
    }

    @Override
    public void run() {
        adminWriters.add(out);
        System.out.println("Admin-like connection from " + socket.getInetAddress().getHostAddress());
        try {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.trim().isEmpty())
                    continue;
                if (line.startsWith("TO:")) {
                    processTo(line);
                } else if (line.startsWith("CMD:")) {
                    processCmd(line);
                }
            }
        } catch (IOException ex) {
            // ignore / log
            ex.printStackTrace();
        } finally {
            try {
                socket.close();
            } catch (Exception ignore) {
            }
            adminWriters.remove(out);
        }
    }

    private void processTo(String message) {
        String[] parts = message.split(":", 3);
        if (parts.length >= 3) {
            try {
                int targetId = Integer.parseInt(parts[1]);
                String msg = parts[2];
                PrintWriter targetPw = msgWriters.get(targetId);
                if (targetPw != null) {
                    targetPw.println("ADMIN:" + msg);
                } else {
                    System.err.println("No msg channel for employee id=" + targetId + " — message dropped");
                }
                try {
                    db.DBHelper.saveMessage(targetId, msg, true);
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            } catch (NumberFormatException nfe) {
                System.err.println("Invalid TO: target id: " + parts[1]);
            }
        }
    }

    private void processCmd(String message) {
        String[] parts = message.split(":", 3);
        if (parts.length >= 3) {
            try {
                int targetId = Integer.parseInt(parts[1]);
                String cmd = parts[2];
                for (Employe ee : employes) {
                    if (ee.getId() == targetId && ee.getSocket() != null && !ee.getSocket().isClosed()) {
                        try {
                            PrintWriter outEmp = new PrintWriter(ee.getSocket().getOutputStream(), true);
                            outEmp.println(cmd);
                        } catch (IOException ex) {
                            ex.printStackTrace();
                        }
                    }
                }
            } catch (NumberFormatException nfe) {
                System.err.println("Invalid CMD: target id: " + parts[1]);
            }
        }
    }
}
