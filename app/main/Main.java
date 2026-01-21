package app.main;
import javax.swing.SwingUtilities;
import app.application.ApplicationPrincipale;
public class Main {
    public static void main(String[] args) {
        // ServeurSocket serveur = new ServeurSocket(5000);
        ApplicationPrincipale app = new ApplicationPrincipale();
        SwingUtilities.invokeLater(() -> app.setVisible(true));
    }
}
