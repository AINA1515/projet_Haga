package test;

import application.ApplicationPrincipale;
import serveur.ServeurSocket;

public class StartServerNoAuth {
    public static void main(String[] args) throws Exception {
        // Start the UI (on EDT) and create a server without login
        javax.swing.SwingUtilities.invokeLater(() -> {
            ApplicationPrincipale app = new ApplicationPrincipale();
            app.setVisible(true);
            try {
                // add a dummy employee to see the list
                app.getEmployesList().add(new employe.Employe(0, "TestNoDB", null));
                ServeurSocket srv = new ServeurSocket(5000, app.getEmployesList(), app);
                app.setServeur(srv);
                srv.start();
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
}
