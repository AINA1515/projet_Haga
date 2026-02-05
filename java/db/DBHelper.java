package db;

import java.sql.*;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.ArrayList;
import java.util.List;

public class DBHelper {
    // Update these if your DB uses different credentials
    // Use the adminSys database as configured
    private static final String DB_NAME = "adminSys";
    private static final String USER = "root";
    private static final String PASS = "";

    // Default host for admin (localhost)
    private static String dbHost = "localhost";

    private static final Logger LOG = Logger.getLogger(DBHelper.class.getName());

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            LOG.log(Level.SEVERE, "JDBC Driver not found", e);
        }
    }

    /**
     * Configure the database host for client connections.
     * Admin should use localhost (default), clients should set the server IP.
     */
    public static void setDbHost(String host) {
        if (host != null && !host.trim().isEmpty()) {
            dbHost = host.trim();
        }
    }

    /**
     * Get the current database host.
     */
    public static String getDbHost() {
        return dbHost;
    }

    /**
     * Build the JDBC URL with the current host.
     */
    private static String getUrl() {
        return "jdbc:mysql://" + dbHost + ":3306/" + DB_NAME + "?serverTimezone=UTC";
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(getUrl(), USER, PASS);
    }

    /**
     * Ensure an employee exists in the employee table. Returns the employee id.
     * If not present, inserts a new row.
     * Matching is done by name + ip if ip is provided; otherwise by name.
     */
    public static int ensureEmployeeExists(String nom, String ip) throws SQLException {
        try (Connection c = getConnection()) {
            // Try to find by name+ip first
            String q;
            if (ip != null && !ip.isEmpty()) {
                q = "SELECT id FROM employee WHERE nom = ? AND ip = ? LIMIT 1";
                try (PreparedStatement ps = c.prepareStatement(q)) {
                    ps.setString(1, nom);
                    ps.setString(2, ip);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) return rs.getInt(1);
                    }
                }
            }

            // fallback to name match
            q = "SELECT id FROM employee WHERE nom = ? LIMIT 1";
            try (PreparedStatement ps = c.prepareStatement(q)) {
                ps.setString(1, nom);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return rs.getInt(1);
                }
            }

            // insert
            q = "INSERT INTO employee (nom, prenom, ip) VALUES (?, '', ?)";
            try (PreparedStatement ps = c.prepareStatement(q, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, nom);
                ps.setString(2, ip == null ? "" : ip);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) return rs.getInt(1);
                }
            }
        }
        return 0;
    }

    public static boolean verifyAdmin(String mail, String mdp) throws SQLException {
        try (Connection c = getConnection()) {
            String q = "SELECT id FROM login WHERE mail = ? AND mdp = ? LIMIT 1";
            try (PreparedStatement ps = c.prepareStatement(q)) {
                ps.setString(1, mail);
                ps.setString(2, mdp);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        }
    }

    public static void saveMessage(int employeeId, String message, boolean isAdmin) throws SQLException {
        try (Connection c = getConnection()) {
            String q = "INSERT INTO message (idEmployee, message, date, isAdmin) VALUES (?, ?, NOW(), ?)";
            try (PreparedStatement ps = c.prepareStatement(q)) {
                ps.setInt(1, employeeId);
                ps.setString(2, message);
                ps.setBoolean(3, isAdmin);
                ps.executeUpdate();
            }
        }
    }

    public static List<String> loadMessages(int employeeId) throws SQLException {
        List<String> out = new ArrayList<>();
        try (Connection c = getConnection()) {
            String q = "SELECT message, isAdmin, date FROM message WHERE idEmployee = ? ORDER BY date";
            try (PreparedStatement ps = c.prepareStatement(q)) {
                ps.setInt(1, employeeId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String msg = rs.getString("message");
                        boolean isAdmin = rs.getBoolean("isAdmin");
                        java.sql.Timestamp ts = rs.getTimestamp("date");
                        String prefix = isAdmin ? "Admin" : "Employé";
                        out.add(String.format("%s [%s]: %s", prefix, ts == null ? "" : ts.toString(), msg));
                    }
                }
            }
        }
        return out;
    }

    public static boolean employeeExists(int id) throws SQLException {
        try (Connection c = getConnection()) {
            String q = "SELECT id FROM employee WHERE id = ? LIMIT 1";
            try (PreparedStatement ps = c.prepareStatement(q)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        }
    }

    public static String getEmployeeName(int id) throws SQLException {
        try (Connection c = getConnection()) {
            String q = "SELECT nom FROM employee WHERE id = ? LIMIT 1";
            try (PreparedStatement ps = c.prepareStatement(q)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return rs.getString(1);
                }
            }
        }
        return null;
    }

    /**
     * Récupère l'adresse IP d'un employé par son ID.
     * @param id L'ID de l'employé
     * @return L'adresse IP ou null si non trouvée
     */
    public static String getEmployeeIp(int id) throws SQLException {
        try (Connection c = getConnection()) {
            String q = "SELECT ip FROM employee WHERE id = ? LIMIT 1";
            try (PreparedStatement ps = c.prepareStatement(q)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return rs.getString(1);
                }
            }
        }
        return null;
    }

    /**
     * Return employee id matching nom + prenom, or 0 if not found.
     */
    public static int getEmployeeIdByNomPrenom(String nom, String prenom) throws SQLException {
        try (Connection c = getConnection()) {
            String q = "SELECT id FROM employee WHERE nom = ? AND prenom = ? LIMIT 1";
            try (PreparedStatement ps = c.prepareStatement(q)) {
                ps.setString(1, nom);
                ps.setString(2, prenom == null ? "" : prenom);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return rs.getInt(1);
                }
            }
        }
        return 0;
    }

    /**
     * Verify that an employee row with the given id has the specified nom and prenom.
     * Case-insensitive comparison.
     * Si le prénom en BDD est vide/NULL, on accepte n'importe quel prénom.
     */
    public static boolean verifyEmployeeNomPrenomId(int id, String nom, String prenom) throws SQLException {
        try (Connection c = getConnection()) {
            // D'abord, essayer avec nom + prénom exact
            String q = "SELECT id FROM employee WHERE id = ? AND LOWER(nom) = LOWER(?) AND (LOWER(prenom) = LOWER(?) OR prenom IS NULL OR prenom = '') LIMIT 1";
            try (PreparedStatement ps = c.prepareStatement(q)) {
                ps.setInt(1, id);
                ps.setString(2, nom);
                ps.setString(3, prenom == null ? "" : prenom);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return true;
                    }
                }
            }
            
            // Si pas trouvé, essayer juste avec id + nom (ignore prénom)
            q = "SELECT id FROM employee WHERE id = ? AND LOWER(nom) = LOWER(?) LIMIT 1";
            try (PreparedStatement ps = c.prepareStatement(q)) {
                ps.setInt(1, id);
                ps.setString(2, nom);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        }
    }

    // Ensure the app_report table exists
    private static void ensureAppReportTable() throws SQLException {
        try (Connection c = getConnection()) {
            String q = "CREATE TABLE IF NOT EXISTS app_report (" +
                    "id INT AUTO_INCREMENT PRIMARY KEY, " +
                    "idEmployee INT NOT NULL, " +
                    "appName VARCHAR(255) NOT NULL, " +
                    "statut VARCHAR(100), " +
                    "mem_mb INT, " +
                    "cpu_percent DOUBLE, " +
                    "date DATETIME DEFAULT CURRENT_TIMESTAMP, " +
                    "FOREIGN KEY (idEmployee) REFERENCES employee(id) ON DELETE CASCADE" +
                    ") ENGINE=InnoDB";
            try (PreparedStatement ps = c.prepareStatement(q)) {
                ps.execute();
            }
        }
    }

    public static void saveAppReport(int employeeId, String appName, String statut, Integer memMb, Double cpuPercent) throws SQLException {
        ensureAppReportTable();
        try (Connection c = getConnection()) {
            String q = "INSERT INTO app_report (idEmployee, appName, statut, mem_mb, cpu_percent, date) VALUES (?, ?, ?, ?, ?, NOW())";
            try (PreparedStatement ps = c.prepareStatement(q)) {
                ps.setInt(1, employeeId);
                ps.setString(2, appName);
                ps.setString(3, statut == null ? "" : statut);
                if (memMb == null) ps.setNull(4, java.sql.Types.INTEGER); else ps.setInt(4, memMb);
                if (cpuPercent == null) ps.setNull(5, java.sql.Types.DOUBLE); else ps.setDouble(5, cpuPercent);
                ps.executeUpdate();
            }
        }
    }

    /**
     * Aggregated usage query. groupBy = "day" or "hour"
     * Returns a list of String arrays: [periodLabel, avgMemMb, avgCpuPercent, samples]
     */
    public static List<String[]> getAppUsageAggregated(int employeeId, String appName, java.sql.Timestamp from, java.sql.Timestamp to, String groupBy) throws SQLException {
        List<String[]> out = new ArrayList<>();
        ensureAppReportTable();
        try (Connection c = getConnection()) {
            String q;
            if ("day".equalsIgnoreCase(groupBy)) {
                q = "SELECT DATE(date) as period, AVG(mem_mb) as avg_mem, AVG(cpu_percent) as avg_cpu, COUNT(*) as samples " +
                        "FROM app_report WHERE idEmployee = ? AND appName = ? AND date BETWEEN ? AND ? GROUP BY DATE(date) ORDER BY DATE(date)";
            } else {
                // hour grouping: group by date and hour
                q = "SELECT DATE(date) as day, HOUR(date) as hour, AVG(mem_mb) as avg_mem, AVG(cpu_percent) as avg_cpu, COUNT(*) as samples " +
                        "FROM app_report WHERE idEmployee = ? AND appName = ? AND date BETWEEN ? AND ? GROUP BY DATE(date), HOUR(date) ORDER BY DATE(date), HOUR(date)";
            }
            try (PreparedStatement ps = c.prepareStatement(q)) {
                ps.setInt(1, employeeId);
                ps.setString(2, appName);
                ps.setTimestamp(3, from);
                ps.setTimestamp(4, to);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        if ("day".equalsIgnoreCase(groupBy)) {
                            String period = rs.getString("period");
                            String avgMem = rs.getString("avg_mem");
                            String avgCpu = rs.getString("avg_cpu");
                            String samples = rs.getString("samples");
                            out.add(new String[]{period, avgMem, avgCpu, samples});
                        } else {
                            String day = rs.getString("day");
                            int hour = rs.getInt("hour");
                            String period = day + " " + String.format("%02d:00", hour);
                            String avgMem = rs.getString("avg_mem");
                            String avgCpu = rs.getString("avg_cpu");
                            String samples = rs.getString("samples");
                            out.add(new String[]{period, avgMem, avgCpu, samples});
                        }
                    }
                }
            }
        }
        return out;
    }
}
