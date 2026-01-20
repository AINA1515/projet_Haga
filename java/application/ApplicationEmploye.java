package java.application;
public class ApplicationEmploye {
    String nom, statut, memoire, cpu;

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }

    public String getMemoire() {
        return memoire;
    }

    public void setMemoire(String memoire) {
        this.memoire = memoire;
    }

    public String getCpu() {
        return cpu;
    }

    public void setCpu(String cpu) {
        this.cpu = cpu;
    }

    ApplicationEmploye(String n, String s, String m, String c) {
        nom = n;
        statut = s;
        memoire = m;
        cpu = c;
    }

}
