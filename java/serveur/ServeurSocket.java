package java.serveur;

import java.io.BufferedReader; // Remplacez java.awt.List par java.util.List
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.employe.Employe;

public class ServeurSocket extends Thread {

    private ServerSocket serverSocket;
    private List<Employe> employes;
    
    public ServeurSocket() {
        // Constructeur par défaut
    }

    public ServeurSocket(ServerSocket serverSocket) {
        this.serverSocket = serverSocket;
    }

    public ServeurSocket(List<Employe> employes) {
        this.employes = employes;
    }

    public ServeurSocket(ServerSocket serverSocket, List<Employe> employes) {
        this.serverSocket = serverSocket;
        this.employes = employes;
    }
    
    public ServerSocket getServerSocket() {
        return serverSocket;
    }

    public void setServerSocket(ServerSocket serverSocket) {
        this.serverSocket = serverSocket;
    }

    public List<Employe> getEmployes() {
        return employes;
    }

    public void setEmployes(List<Employe> employes) {
        this.employes = employes;
    }

    public ServeurSocket(int port, List<Employe> employes) throws IOException {
        this.serverSocket = new ServerSocket(port);
        this.employes = employes;
    }

    @Override
    public void run() {
        while (true) {
            try {
                Socket socket = serverSocket.accept();

                BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream()));

                String nomEmploye = in.readLine(); // 👈 NOM
                Employe emp = new Employe(nomEmploye, socket);

                employes.add(emp);

                System.out.println("Employé connecté : " + nomEmploye);

            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}