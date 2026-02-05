package client;

import java.io.*;
import java.util.List;

public class CommandExecutor {

    private static final List<String> ALLOWED_COMMANDS = List.of(
            "ps", "uptime", "free", "df");

    public static String execute(String command) throws IOException {
        // Defensive: do not execute protocol lines or commands that contain protocol
        // tokens
        if (command == null)
            command = "";
        // normalize NBSP etc and remove invisible format characters
        command = command.replace('\u00A0', ' ').replace('\u2007', ' ').replace('\u202F', ' ');
        command = command.replaceAll("\\p{Cf}", "");
        String trimmed = command.trim();
        String upper = trimmed.toUpperCase();
        String[] forbiddenTokens = new String[] { "HIST:", "ADMIN:", "FROM:", "TO:", "MSG:", "ID:", "BEGIN_OUTPUT",
                "END_OUTPUT", "APP:" };
        for (String p : forbiddenTokens) {
            String pu = p.toUpperCase();
            if (upper.startsWith(pu) || upper.contains(pu)) {
                return "[Refused to execute protocol line or token] ";
            }
        }

        // Execute any other command (admin-sent commands are allowed per user's
        // request)
        Process process = new ProcessBuilder("bash", "-c", command).start();

        StringBuilder output = new StringBuilder();
        try (BufferedReader stdout = new BufferedReader(
                new InputStreamReader(process.getInputStream()));
                BufferedReader stderr = new BufferedReader(
                        new InputStreamReader(process.getErrorStream()))) {

            String line;
            while ((line = stdout.readLine()) != null) {
                output.append(line).append("\n");
            }
            while ((line = stderr.readLine()) != null) {
                output.append("ERR: ").append(line).append("\n");
            }
        }
        return output.toString();
    }

    private static boolean isAllowed(String command) {
        return ALLOWED_COMMANDS.stream().anyMatch(command::startsWith);
    }
}
