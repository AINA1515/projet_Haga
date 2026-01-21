package employe;
import java.net.Socket;

public class Employe {
    int id;
    String nom;
    Socket socket;

    public Employe(int id, String nom, Socket socket) {
        this.id = id;
        this.nom = nom;
        this.socket = socket;
    }

    public Employe(String nom, Socket socket) {
        this(0, nom, socket);
    }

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

    public Socket getSocket() {
        return socket;
    }

    public void setSocket(Socket socket) {
        this.socket = socket;
    }
}
