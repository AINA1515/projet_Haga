package serveur;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Utilitaire pour exécuter des commandes sur une machine distante via SSH.
 * Utilise sshpass pour l'authentification par mot de passe.
 */
public class SSHExecutor {

    // Mot de passe SSH par défaut (peut être modifié)
    private static String sshPassword = "";

    /**
     * Définit le mot de passe SSH à utiliser pour les connexions.
     */
    public static void setPassword(String password) {
        sshPassword = password != null ? password : "";
    }

    /**
     * Récupère le mot de passe SSH actuel.
     */
    public static String getPassword() {
        return sshPassword;
    }

    /**
     * Exécute une commande sur une machine distante via SSH avec sshpass.
     * 
     * @param host     L'adresse IP ou hostname de la machine distante
     * @param user     Le nom d'utilisateur SSH (ex: "root", "aina")
     * @param command  La commande à exécuter sur la machine distante
     * @param timeoutSeconds Timeout en secondes (0 = pas de timeout)
     * @return         Le résultat de la commande (stdout)
     * @throws Exception Si la connexion échoue ou timeout
     */
    public static String executeCommand(String host, String user, String command, int timeoutSeconds) throws Exception {
        List<String> cmd = new ArrayList<>();
        
        // Utiliser sshpass si un mot de passe est défini
        if (sshPassword != null && !sshPassword.isEmpty()) {
            cmd.add("sshpass");
            cmd.add("-p");
            cmd.add(sshPassword);
        }
        
        cmd.add("ssh");
        cmd.add("-o");
        cmd.add("StrictHostKeyChecking=no");
        
        // Ne pas utiliser BatchMode si on a un mot de passe via sshpass
        if (sshPassword == null || sshPassword.isEmpty()) {
            cmd.add("-o");
            cmd.add("BatchMode=yes");
        }
        
        if (timeoutSeconds > 0) {
            cmd.add("-o");
            cmd.add("ConnectTimeout=" + timeoutSeconds);
        }
        cmd.add(user + "@" + host);
        cmd.add(command);

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process process = pb.start();

        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
            }
        }

        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new Exception("SSH failed (code " + exitCode + "): " + output.toString().trim());
        }

        return output.toString();
    }

    /**
     * Exécute une commande SSH avec un utilisateur par défaut et timeout de 10 secondes.
     */
    public static String executeCommand(String host, String command) throws Exception {
        return executeCommand(host, "root", command, 10);
    }

    /**
     * Récupère la liste des processus en cours sur une machine distante.
     * Filtre pour montrer principalement les applications utilisateur.
     * 
     * @param host L'adresse IP de la machine distante
     * @param user Le nom d'utilisateur SSH
     * @return Liste de ProcessInfo contenant les infos des processus
     */
    public static List<ProcessInfo> getRunningProcesses(String host, String user) throws Exception {
        // Commande pour obtenir les processus avec CPU > 0 ou mémoire significative
        // Trier par CPU décroissant pour voir les apps actives en premier
        String command = "ps aux --sort=-%cpu | head -60";
        String output = executeCommand(host, user, command, 15);

        List<ProcessInfo> processes = new ArrayList<>();
        String[] lines = output.split("\n");

        // Liste des processus système à ignorer
        java.util.Set<String> ignoredProcesses = new java.util.HashSet<>(java.util.Arrays.asList(
            "kworker", "ksoftirqd", "kswapd", "migration", "watchdog", "cpuhp",
            "rcu_sched", "rcu_bh", "netns", "kdevtmpfs", "khungtaskd", "oom_reaper",
            "writeback", "kcompactd", "ksmd", "khugepaged", "kintegrityd", "kblockd",
            "blkcg_punt", "tpm", "ata_sff", "scsi", "ipv6_addrconf", "kstrp",
            "zswap", "kthrotld", "irq", "acpi", "nvme", "mld", "inet_frag",
            "systemd-journal", "systemd-udevd", "dbus-daemon", "polkitd",
            "accounts-daemon", "udisksd", "upowerd", "rtkit-daemon", "colord",
            "thermald", "cupsd", "cups-browsed", "avahi-daemon", "NetworkManager",
            "wpa_supplicant", "ModemManager", "bluetoothd", "packagekitd",
            "fwupd", "bolt", "gdm", "at-spi", "ibus", "gvfs", "goa-daemon",
            "evolution-source", "tracker", "xdg-document", "xdg-permission",
            "pipewire", "wireplumber", "pulseaudio", "dconf-service", "gsd-",
            "gnome-keyring", "ssh-agent", "gpg-agent", "gcr-ssh-agent",
            "bash", "sh", "zsh", "fish", "csh", "ps", "head", "grep", "cat",
            "sleep", "sshd", "login", "agetty", "init", "systemd"
        ));

        // Skip header line
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;

            // Parse the ps aux output
            String[] parts = line.split("\\s+", 11);
            if (parts.length >= 11) {
                try {
                    String processUser = parts[0];
                    int pid = Integer.parseInt(parts[1]);
                    double cpu = Double.parseDouble(parts[2]);
                    double mem = Double.parseDouble(parts[3]);
                    long rss = Long.parseLong(parts[5]); // Resident memory in KB
                    String stat = parts[7];
                    String fullCommand = parts[10];

                    // Extraire le nom de l'application de façon intelligente
                    String appName = extractAppName(fullCommand);
                    
                    // Ignorer les processus système
                    boolean isIgnored = false;
                    String lowerName = appName.toLowerCase();
                    for (String ignored : ignoredProcesses) {
                        if (lowerName.startsWith(ignored.toLowerCase()) || lowerName.contains(ignored.toLowerCase())) {
                            isIgnored = true;
                            break;
                        }
                    }
                    
                    // Ignorer les processus kernel (entre crochets) et ceux avec peu de ressources
                    if (isIgnored || appName.startsWith("[") || appName.isEmpty()) {
                        continue;
                    }
                    
                    // Garder si: CPU > 0.1% OU mémoire > 50MB OU c'est une app connue
                    long memMb = rss / 1024;
                    boolean isKnownApp = isKnownApplication(appName);
                    if (cpu < 0.1 && memMb < 50 && !isKnownApp) {
                        continue;
                    }

                    ProcessInfo info = new ProcessInfo(appName, "", memMb + "", String.format("%.1f", cpu), pid);
                    processes.add(info);
                } catch (NumberFormatException e) {
                    // Skip malformed lines
                }
            }
        }

        // Regrouper les processus par nom d'application
        java.util.Map<String, AppAggregate> aggregated = new java.util.LinkedHashMap<>();
        for (ProcessInfo p : processes) {
            String key = p.name;
            AppAggregate agg = aggregated.get(key);
            if (agg == null) {
                agg = new AppAggregate(key);
                aggregated.put(key, agg);
            }
            agg.addProcess(p);
        }

        // Convertir en liste finale
        List<ProcessInfo> result = new ArrayList<>();
        for (AppAggregate agg : aggregated.values()) {
            // Déterminer le statut basé sur le CPU total
            String status;
            if (agg.totalCpu > 10.0) {
                status = "🔥 Très actif";
            } else if (agg.totalCpu > 2.0) {
                status = "🔥 Actif";
            } else if (agg.totalCpu > 0.5) {
                status = "▶️ En cours";
            } else {
                status = "� Idle";
            }
            
            // Ajouter le nombre de processus si > 1
            String name = agg.name;
            if (agg.processCount > 1) {
                name = agg.name + " (" + agg.processCount + " proc.)";
            }
            
            result.add(new ProcessInfo(name, status, agg.totalMemMb + " MB", String.format("%.1f%%", agg.totalCpu), agg.mainPid));
        }

        // Trier par CPU décroissant
        result.sort((a, b) -> {
            double cpuA = Double.parseDouble(a.cpu.replace("%", "").replace(",", "."));
            double cpuB = Double.parseDouble(b.cpu.replace("%", "").replace(",", "."));
            return Double.compare(cpuB, cpuA);
        });

        // Limiter à 20 résultats max
        if (result.size() > 20) {
            result = result.subList(0, 20);
        }

        return result;
    }

    /**
     * Classe interne pour agréger les processus d'une même application.
     */
    private static class AppAggregate {
        String name;
        double totalCpu = 0;
        long totalMemMb = 0;
        int processCount = 0;
        int mainPid = 0;

        AppAggregate(String name) {
            this.name = name;
        }

        void addProcess(ProcessInfo p) {
            try {
                totalCpu += Double.parseDouble(p.cpu.replace(",", "."));
                totalMemMb += Long.parseLong(p.memory.replace(" MB", "").trim());
            } catch (NumberFormatException e) {
                // ignore
            }
            processCount++;
            if (mainPid == 0) mainPid = p.pid;
        }
    }

    /**
     * Extrait un nom d'application lisible depuis une ligne de commande.
     */
    private static String extractAppName(String fullCommand) {
        // Prendre le premier mot (le programme)
        String[] cmdParts = fullCommand.split("\\s+");
        String cmd = cmdParts[0];
        
        // Enlever le chemin complet
        if (cmd.contains("/")) {
            cmd = cmd.substring(cmd.lastIndexOf("/") + 1);
        }
        
        // Cas spéciaux: java, python, node - prendre l'argument principal
        if ((cmd.equals("java") || cmd.equals("python") || cmd.equals("python3") || 
             cmd.equals("node") || cmd.equals("ruby")) && cmdParts.length > 1) {
            // Chercher le jar ou le script
            for (int i = 1; i < cmdParts.length; i++) {
                String arg = cmdParts[i];
                if (arg.endsWith(".jar") || arg.endsWith(".py") || arg.endsWith(".js") || arg.endsWith(".rb")) {
                    if (arg.contains("/")) {
                        arg = arg.substring(arg.lastIndexOf("/") + 1);
                    }
                    return cmd + " (" + arg + ")";
                }
                // Pour java avec -jar
                if (arg.equals("-jar") && i + 1 < cmdParts.length) {
                    String jar = cmdParts[i + 1];
                    if (jar.contains("/")) {
                        jar = jar.substring(jar.lastIndexOf("/") + 1);
                    }
                    return "Java: " + jar;
                }
            }
        }
        
        // Applications connues - renommer pour plus de clarté
        java.util.Map<String, String> appNames = new java.util.HashMap<>();
        appNames.put("code", "VS Code");
        appNames.put("code-oss", "VS Code");
        appNames.put("firefox", "Firefox");
        appNames.put("firefox-esr", "Firefox");
        appNames.put("chrome", "Chrome");
        appNames.put("chromium", "Chromium");
        appNames.put("brave", "Brave");
        appNames.put("gnome-shell", "GNOME Shell");
        appNames.put("nautilus", "Fichiers");
        appNames.put("gnome-terminal", "Terminal");
        appNames.put("konsole", "Konsole");
        appNames.put("xterm", "Terminal");
        appNames.put("thunderbird", "Thunderbird");
        appNames.put("libreoffice", "LibreOffice");
        appNames.put("soffice.bin", "LibreOffice");
        appNames.put("vlc", "VLC");
        appNames.put("spotify", "Spotify");
        appNames.put("discord", "Discord");
        appNames.put("slack", "Slack");
        appNames.put("teams", "Teams");
        appNames.put("zoom", "Zoom");
        appNames.put("gimp", "GIMP");
        appNames.put("inkscape", "Inkscape");
        appNames.put("blender", "Blender");
        appNames.put("steam", "Steam");
        appNames.put("mysql", "MySQL");
        appNames.put("mysqld", "MySQL Server");
        appNames.put("postgres", "PostgreSQL");
        appNames.put("mongod", "MongoDB");
        appNames.put("redis-server", "Redis");
        appNames.put("nginx", "Nginx");
        appNames.put("apache2", "Apache");
        appNames.put("httpd", "Apache");
        appNames.put("Xorg", "X Server");
        appNames.put("Xwayland", "XWayland");
        appNames.put("gnome-software", "Logiciels");
        appNames.put("update-notifier", "Mises à jour");
        appNames.put("gedit", "Éditeur de texte");
        appNames.put("evince", "Visionneur PDF");
        appNames.put("eog", "Visionneur d'images");
        appNames.put("totem", "Vidéos");
        appNames.put("rhythmbox", "Musique");
        
        String lowerCmd = cmd.toLowerCase();
        if (appNames.containsKey(lowerCmd)) {
            return appNames.get(lowerCmd);
        }
        
        // Tronquer si trop long
        if (cmd.length() > 25) {
            cmd = cmd.substring(0, 22) + "...";
        }
        
        return cmd;
    }

    /**
     * Vérifie si c'est une application connue qu'on veut toujours afficher.
     */
    private static boolean isKnownApplication(String appName) {
        String lower = appName.toLowerCase();
        return lower.contains("code") || lower.contains("firefox") || lower.contains("chrome") ||
               lower.contains("brave") || lower.contains("terminal") || lower.contains("nautilus") ||
               lower.contains("libreoffice") || lower.contains("gimp") || lower.contains("vlc") ||
               lower.contains("spotify") || lower.contains("discord") || lower.contains("java") ||
               lower.contains("mysql") || lower.contains("postgres") || lower.contains("gnome-shell");
    }

    /**
     * Récupère la liste des processus en utilisant une commande alternative (top -b).
     */
    public static List<ProcessInfo> getRunningProcessesTop(String host, String user) throws Exception {
        // Utiliser top en mode batch pour une seule itération
        String command = "top -b -n 1 | head -30";
        String output = executeCommand(host, user, command, 15);

        List<ProcessInfo> processes = new ArrayList<>();
        String[] lines = output.split("\n");

        boolean headerPassed = false;
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;

            // Chercher la ligne d'en-tête (PID USER PR NI VIRT RES SHR S %CPU %MEM TIME+ COMMAND)
            if (line.startsWith("PID") || line.contains("PID")) {
                headerPassed = true;
                continue;
            }

            if (!headerPassed) continue;

            String[] parts = line.split("\\s+", 12);
            if (parts.length >= 12) {
                try {
                    int pid = Integer.parseInt(parts[0]);
                    double cpu = Double.parseDouble(parts[8].replace(",", "."));
                    double mem = Double.parseDouble(parts[9].replace(",", "."));
                    String processName = parts[11];

                    String appName = processName;
                    if (processName.contains("/")) {
                        appName = processName.substring(processName.lastIndexOf("/") + 1);
                    }

                    String status = "Actif";
                    long memMb = (long) (mem * 100); // Approximation

                    ProcessInfo info = new ProcessInfo(appName, status, memMb + " MB", String.format("%.1f%%", cpu), pid);
                    processes.add(info);
                } catch (NumberFormatException e) {
                    // Skip
                }
            }
        }

        return processes;
    }

    /**
     * Classe représentant les informations d'un processus.
     */
    public static class ProcessInfo {
        public final String name;
        public final String status;
        public final String memory;
        public final String cpu;
        public final int pid;

        public ProcessInfo(String name, String status, String memory, String cpu, int pid) {
            this.name = name;
            this.status = status;
            this.memory = memory;
            this.cpu = cpu;
            this.pid = pid;
        }

        @Override
        public String toString() {
            return String.format("ProcessInfo{name='%s', status='%s', memory='%s', cpu='%s', pid=%d}",
                    name, status, memory, cpu, pid);
        }
    }
}
