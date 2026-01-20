package java.employe;
import java.net.Socket;

public class Employe {
    String nom;
    Socket socket;

    public Employe(String nom, Socket socket) {
        this.nom = nom;
        this.socket = socket;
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
