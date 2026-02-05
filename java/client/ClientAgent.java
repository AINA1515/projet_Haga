package client;

import java.io.*;
import java.net.Socket;
import javax.swing.SwingUtilities;

public class ClientAgent {

    private final String adminIp;
    private final int adminPort;
    private final MainPanel mainPanel;
    private final int employeeId;
    private final String employeeName;

    private Socket socket;
    private PrintWriter out;

    // netcat process for messages
    private final boolean useNetcatForMessages;
    private final int msgPort;
    private Process ncProcess;
    private BufferedWriter ncIn;
    private BufferedReader ncOut;

    public ClientAgent(String adminIp, int adminPort, MainPanel mainPanel, int employeeId, String employeeName) {
        this(adminIp, adminPort, mainPanel, employeeId, employeeName, false, adminPort);
    }

    public ClientAgent(String adminIp, int adminPort, MainPanel mainPanel, int employeeId, String employeeName,
            boolean useNetcatForMessages, int msgPort) {
        this.adminIp = adminIp;
        this.adminPort = adminPort;
        this.mainPanel = mainPanel;
        this.employeeId = employeeId;
        this.employeeName = employeeName;
        this.useNetcatForMessages = useNetcatForMessages;
        this.msgPort = msgPort;
    }

    public void start() {
        Thread agentThread = new Thread(() -> {
            try {
                socket = new Socket(adminIp, adminPort);
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);

                // send initial identification line (ID:id:name) or name if id == 0
                if (employeeId > 0) {
                    out.println("ID:" + employeeId + ":" + employeeName);
                } else {
                    out.println(employeeName);
                }

                SwingUtilities.invokeLater(() -> mainPanel.addSystemMessage("Connecté au serveur Admin"));

                // if configured, start netcat process for messages
                if (useNetcatForMessages) {
                    try {
                        ProcessBuilder pb = new ProcessBuilder("nc", adminIp, Integer.toString(msgPort));
                        ncProcess = pb.start();
                        ncIn = new BufferedWriter(new OutputStreamWriter(ncProcess.getOutputStream()));
                        ncOut = new BufferedReader(new InputStreamReader(ncProcess.getInputStream()));
                        // send initial identification for message channel
                        if (employeeId > 0)
                            ncIn.write("MSG:" + employeeId + ":" + employeeName + "\n");
                        else
                            ncIn.write("MSG:0:" + employeeName + "\n");
                        ncIn.flush();

                        // reader thread for netcat output
                        Thread ncReader = new Thread(() -> {
                            try {
                                String l;
                                while (ncOut != null && (l = ncOut.readLine()) != null) {
                                    String lineMsg = l;
                                    // if message comes prefixed with ADMIN:, format it
                                    if (lineMsg.startsWith("ADMIN:")) {
                                        String msg = lineMsg.substring("ADMIN:".length());
                                        String ts = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
                                                .format(new java.util.Date());
                                        String display = "Admin " + ts + "\n" + msg + "\n";
                                        SwingUtilities.invokeLater(() -> mainPanel.addMessageBubble(display, false));
                                    } else {
                                        SwingUtilities.invokeLater(() -> mainPanel.addMessageBubble(lineMsg, false));
                                    }
                                }
                            } catch (IOException e) {
                                // ignore
                            }
                        });
                        ncReader.setDaemon(true);
                        ncReader.start();
                    } catch (IOException ex) {
                        SwingUtilities.invokeLater(
                                () -> mainPanel.addSystemMessage("Impossible de démarrer netcat: " + ex.getMessage()));
                    }
                }

                String line;
                StringBuilder commandOutput = null;
                while ((line = in.readLine()) != null) {
                    // normalize non-breaking spaces and similar invisible chars to avoid bypasses
                    if (line != null) {
                        line = line.replace('\u00A0', ' ').replace('\u2007', ' ').replace('\u202F', ' ');
                        // remove invisible format characters (ZERO WIDTH, BOM, etc.)
                        line = line.replaceAll("\\p{Cf}", "");
                    }
                    String trimmedLineForChecks = line == null ? "" : line.trim();
                    if (line.equals("BEGIN_OUTPUT")) {
                        commandOutput = new StringBuilder();
                        continue;
                    }
                    if (line.equals("END_OUTPUT")) {
                        String result = commandOutput == null ? "" : commandOutput.toString();
                        String finalResult = result;
                        SwingUtilities.invokeLater(() -> mainPanel.addMessageBubble(finalResult, false));
                        commandOutput = null;
                        continue;
                    }

                    if (commandOutput != null) {
                        commandOutput.append(line).append('\n');
                        continue;
                    }

                    // normal messages: ADMIN:prefix -> show in UI
                    if (trimmedLineForChecks.startsWith("ADMIN:")) {
                        String msg = trimmedLineForChecks.substring("ADMIN:".length());
                        // Format with Admin name + timestamp similar to admin UI
                        String ts = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date());
                        String display = "Admin " + ts + "\n" + msg + "\n";
                        SwingUtilities.invokeLater(() -> mainPanel.addMessageBubble(display, false));
                        continue;
                    }

                    // history lines sent by server on connect: display them instead of executing
                    if (trimmedLineForChecks.startsWith("HIST:")) {
                        String hist = trimmedLineForChecks.substring("HIST:".length());
                        SwingUtilities.invokeLater(() -> mainPanel.addMessageBubble(hist, false));
                        continue;
                    }

                    // Defensive: if the line looks like a protocol message, don't execute it as
                    // shell command
                    String[] protoPrefixes = new String[] { "ADMIN:", "FROM:", "TO:", "MSG:", "ID:", "BEGIN_OUTPUT",
                            "END_OUTPUT", "APP:" };
                    boolean isProto = false;
                    String normalizedUpper = trimmedLineForChecks.toUpperCase();
                    for (String p : protoPrefixes)
                        if (normalizedUpper.startsWith(p)) {
                            isProto = true;
                            break;
                        }
                    // additionally treat any occurrence of HIST: (even not at start) as protocol
                    // (case-insensitive)
                    if (!isProto && normalizedUpper.contains("HIST:"))
                        isProto = true;
                    if (isProto) {
                        // show it as a system message instead of executing
                        SwingUtilities.invokeLater(
                                () -> mainPanel.addSystemMessage("Ignored protocol line: " + trimmedLineForChecks));
                        continue;
                    }

                    // Otherwise treat as a command from the server: execute locally and return the
                    // output
                    try {
                        // DIAG LOG: dump the raw line and its codepoints to stderr to trace why HIST:
                        // would be executed
                        try {
                            String raw = line == null ? "<null>" : line;
                            StringBuilder cp = new StringBuilder();
                            for (int i = 0; i < raw.length(); i++) {
                                cp.append(String.format("%04x ", (int) raw.charAt(i)));
                            }
                            System.err.println("[DIAG] ClientAgent about to exec command, raw='" + raw + "' codepoints="
                                    + cp.toString());
                        } catch (Throwable t) {
                            t.printStackTrace();
                        }
                        String result = CommandExecutor.execute(line);
                        // send back bounded output
                        if (out != null) {
                            out.println("BEGIN_OUTPUT");
                            // send result line by line to preserve newlines
                            if (result != null && !result.isEmpty()) {
                                String[] resLines = result.split("\n");
                                for (String rl : resLines)
                                    out.println(rl);
                            }
                            out.println("END_OUTPUT");
                        }
                        String finalResult = result;
                        SwingUtilities.invokeLater(() -> mainPanel.addMessageBubble(finalResult, false));
                    } catch (Exception ex) {
                        String err = "ERROR: " + ex.getMessage();
                        if (out != null) {
                            out.println("BEGIN_OUTPUT");
                            out.println(err);
                            out.println("END_OUTPUT");
                        }
                        SwingUtilities.invokeLater(() -> mainPanel.addMessageBubble(err, false));
                    }
                }

            } catch (IOException ex) {
                SwingUtilities
                        .invokeLater(() -> mainPanel.addSystemMessage("Erreur de connexion : " + ex.getMessage()));
            } finally {
                try {
                    if (socket != null)
                        socket.close();
                } catch (Exception ignore) {
                }
                try {
                    if (ncProcess != null)
                        ncProcess.destroy();
                } catch (Exception ignore) {
                }
            }
        });
        agentThread.setDaemon(true);
        agentThread.start();
    }

    /**
     * Stop the agent: close socket and destroy netcat process if any.
     */
    public void stop() {
        try {
            if (socket != null && !socket.isClosed()) {
                try {
                    socket.close();
                } catch (Exception ignore) {
                }
            }
        } catch (Exception ignore) {
        }
        try {
            if (ncProcess != null) {
                try {
                    ncProcess.destroy();
                } catch (Exception ignore) {
                }
            }
        } catch (Exception ignore) {
        }
        SwingUtilities.invokeLater(() -> {
            if (mainPanel != null)
                mainPanel.addSystemMessage("Agent déconnecté");
        });
    }

    public void sendText(String message) {
        try {
            // if using netcat for messages, write to its stdin
            if (useNetcatForMessages && ncIn != null) {
                ncIn.write(message + "\n");
                ncIn.flush();
                System.out.println("Message envoyé via netcat: " + message);
                return;
            }

            if (out != null) {
                out.println(message);
                System.out.println("Message envoyé au serveur Admin : " + message);
            } else if (socket != null && !socket.isClosed()) {
                PrintWriter pw = new PrintWriter(socket.getOutputStream(), true);
                pw.println(message);
            } else {
                System.err.println("Not connected to admin server");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
