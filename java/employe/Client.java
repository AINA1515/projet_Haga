package employe;

import java.net.Socket;

/**
 * Représentation d'un client/employé côté admin.
 * Cette classe est utilisée uniquement par l'application admin pour gérer
 * les informations des employés connectés.
 */
public class Client {
    private int id;
    private String nom;
    private String prenom;
    private String ip;
    private Socket socket;
    private boolean connected;

    public Client() {
        this.connected = false;
    }

    public Client(int id, String nom) {
        this.id = id;
        this.nom = nom;
        this.connected = false;
    }

    public Client(int id, String nom, String prenom) {
        this.id = id;
        this.nom = nom;
        this.prenom = prenom;
        this.connected = false;
    }

    public Client(int id, String nom, String prenom, String ip) {
        this.id = id;
        this.nom = nom;
        this.prenom = prenom;
        this.ip = ip;
        this.connected = false;
    }

    public Client(int id, String nom, Socket socket) {
        this.id = id;
        this.nom = nom;
        this.socket = socket;
        this.connected = socket != null && !socket.isClosed();
    }

    // Getters et Setters
    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getPrenom() {
        return prenom;
    }

    public void setPrenom(String prenom) {
        this.prenom = prenom;
    }

    public String getIp() {
        return ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }

    public Socket getSocket() {
        return socket;
    }

    public void setSocket(Socket socket) {
        this.socket = socket;
        this.connected = socket != null && !socket.isClosed();
    }

    public boolean isConnected() {
        if (socket != null) {
            return !socket.isClosed();
        }
        return connected;
    }

    public void setConnected(boolean connected) {
        this.connected = connected;
    }

    /**
     * Retourne le nom complet (nom + prénom).
     */
    public String getNomComplet() {
        if (prenom != null && !prenom.isEmpty()) {
            return nom + " " + prenom;
        }
        return nom;
    }

    /**
     * Convertit un Employe en Client.
     */
    public static Client fromEmploye(Employe emp) {
        if (emp == null) return null;
        Client c = new Client(emp.getId(), emp.getNom());
        c.setSocket(emp.getSocket());
        return c;
    }

    @Override
    public String toString() {
        return "Client{id=" + id + ", nom='" + nom + "', prenom='" + prenom + "', ip='" + ip + "', connected=" + isConnected() + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Client client = (Client) o;
        return id == client.id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }
}
