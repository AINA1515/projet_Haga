package application;

import java.util.*;
import java.awt.CardLayout;
import javax.swing.*;
import java.awt.*;
import java.util.List;
import employe.Employe;

// ================= LISTE EMPLOYÉS =================
public class JPanelListeEmployes extends JPanel {
    JPanel liste = new JPanel();
    List<Employe> employes;
    private CardLayout cardLayoutRef;
    private JPanel mainPanelRef;

    JPanelListeEmployes(CardLayout cardLayout, JPanel mainPanel, List<Employe> employes, ApplicationPrincipale parent) {
        this.employes = employes;
        this.cardLayoutRef = cardLayout;
        this.mainPanelRef = mainPanel;
        setLayout(new BorderLayout());

        // Top bar with refresh button
        JPanel top = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton refresh = new JButton("Actualiser");
        refresh.addActionListener(e -> rafraichirListe(this.cardLayoutRef, this.mainPanelRef));
        top.add(refresh);
        add(top, BorderLayout.NORTH);

        liste.setLayout(new BoxLayout(liste, BoxLayout.Y_AXIS));
        add(new JScrollPane(liste), BorderLayout.CENTER);
        rafraichirListe(cardLayout, mainPanel);
    }

    void rafraichirListe(CardLayout cardLayout, JPanel mainPanel) {
        liste.removeAll();
        if (employes == null || employes.isEmpty()) {
            JPanel empty = new JPanel(new FlowLayout(FlowLayout.CENTER));
            empty.add(new JLabel("Aucun employé connecté pour le moment."));
            liste.add(empty);
        } else {
            for (Employe e : employes) {
                JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT));

                row.add(new JLabel("🟢 " + e.getNom()));

                JButton btn = new JButton("Voir applications");
                btn.addActionListener(ev -> {
                    // delegate to parent window to show the dashboard for this employee
                    EventQueue.invokeLater(() -> {
                        Window w = SwingUtilities.getWindowAncestor(this);
                        if (w instanceof ApplicationPrincipale) {
                            ApplicationPrincipale ap = (ApplicationPrincipale) w;
                            ap.showDashboardForEmployee(e.getId());
                        }
                    });
                });
                row.add(btn);

                JButton chatBtn = new JButton("Chat");
                chatBtn.addActionListener(ev -> {
                    // delegate to parent window to open per-employee chat
                    try {
                        EventQueue.invokeLater(() -> {
                            // parent is not stored as a field; retrieve top-level window
                            Window w = SwingUtilities.getWindowAncestor(this);
                            if (w instanceof ApplicationPrincipale) {
                                ((ApplicationPrincipale) w).openChatFor(e);
                            }
                        });
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                });
                row.add(chatBtn);
                liste.add(row);
            }
        }

        liste.revalidate();
        liste.repaint();
    }

}