package java.application;

import java.util.*;
import java.awt.CardLayout;
import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.employe.Employe;

// ================= LISTE EMPLOYÉS =================
public class JPanelListeEmployes extends JPanel {
    JPanel liste = new JPanel();
    List<Employe> employes = new ArrayList<>();

    JPanelListeEmployes(CardLayout cardLayout, JPanel mainPanel) {
        setLayout(new BorderLayout());
        liste.setLayout(new BoxLayout(liste, BoxLayout.Y_AXIS));
        add(new JScrollPane(liste), BorderLayout.CENTER);
        rafraichirListe(cardLayout, mainPanel);
    }

    void rafraichirListe(CardLayout cardLayout, JPanel mainPanel) {
        liste.removeAll();

        for (Employe e : employes) {
            JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT));

            row.add(new JLabel("🟢 " + e.getNom()));

            JButton btn = new JButton("Voir applications");
            btn.addActionListener(ev -> {
                cardLayout.show(mainPanel, "DASHBOARD");
            });

            row.add(btn);
            liste.add(row);
        }

        liste.revalidate();
        liste.repaint();
    }

}