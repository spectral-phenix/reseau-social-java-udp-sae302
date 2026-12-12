package com.sae302.serveur;

import java.net.InetAddress;
import java.util.ArrayList;

/**
 * Un utilisateur du réseau social, tel que le serveur le garde en mémoire.
 */
public class Utilisateur {

    private final String email;
    private String motDePasse;                 // stocké en clair, comme demandé par le sujet

    // --- Session ---
    private boolean connecte = false;
    private InetAddress adresse;               // IP du client connecté
    private int port;                          // port UDP du client connecté
    private long derniereActivite;             // heure (ms) de la dernière requête acceptée
    private String statut = "HORS_LIGNE";      // EN_LIGNE, ABSENT, NE_PAS_DERANGER

    // --- Protection anti-force brute ---
    private int echecs = 0;                    // mots de passe faux consécutifs
    private long bloqueJusqua = 0;             // heure (ms) de fin du blocage

    // --- Relations ---
    private final ArrayList<String> amis = new ArrayList<>();
    private final ArrayList<String> invitationsRecues = new ArrayList<>();
    private final ArrayList<String> bloques = new ArrayList<>();      // ceux que j'ai bloqués

    // --- Boîte aux lettres (10 derniers messages) et accusés de lecture ---
    private final ArrayList<Message> boite = new ArrayList<>();
    private final ArrayList<String> vusRecus = new ArrayList<>();     // amis qui ont vu mes messages

    public Utilisateur(String email, String motDePasse) {
        this.email = email;
        this.motDePasse = motDePasse;
    }

    public String getEmail() {
        return email;
    }

    public boolean verifierMotDePasse(String mdp) {
        return motDePasse.equals(mdp);
    }

    public void changerMotDePasse(String nouveau) {
        motDePasse = nouveau;
    }

    // ===================== SESSION =====================

    public void connecter(InetAddress adresse, int port, long maintenant) {
        this.connecte = true;
        this.adresse = adresse;
        this.port = port;
        this.derniereActivite = maintenant;
        this.statut = "EN_LIGNE";
    }

    public void deconnecter() {
        connecte = false;
        adresse = null;
        port = 0;
        statut = "HORS_LIGNE";
    }

    public boolean estConnecte() {
        return connecte;
    }

    public boolean estMemeSession(InetAddress adresse, int port) {
        return connecte && this.adresse.equals(adresse) && this.port == port;
    }

    public void noterActivite(long maintenant) {
        derniereActivite = maintenant;
    }

    /** Vrai si la session est ouverte mais n'a rien envoyé depuis plus de "delai" ms. */
    public boolean estExpiree(long maintenant, long delai) {
        return connecte && maintenant - derniereActivite > delai;
    }

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }

    // ===================== ANTI-FORCE BRUTE =====================

    public boolean estBloqueTemporairement(long maintenant) {
        return maintenant < bloqueJusqua;
    }

    /** Compte un échec. Renvoie vrai si ce nouvel échec déclenche le blocage. */
    public boolean noterEchec(long maintenant, int maxEchecs, long dureeBlocage) {
        echecs++;
        if (echecs >= maxEchecs) {
            echecs = 0;
            bloqueJusqua = maintenant + dureeBlocage;
            return true;
        }
        return false;
    }

    public void remettreEchecsAZero() {
        echecs = 0;
    }

    // ===================== AMIS, INVITATIONS, BLOCAGES =====================

    public boolean estAmi(String autre) {
        return amis.contains(autre);
    }

    public int nombreAmis() {
        return amis.size();
    }

    public void ajouterAmi(String autre) {
        if (!amis.contains(autre)) {
            amis.add(autre);
        }
    }

    public void retirerAmi(String autre) {
        amis.remove(autre);
    }

    public ArrayList<String> getAmis() {
        return amis;
    }

    public boolean aInvitationDe(String autre) {
        return invitationsRecues.contains(autre);
    }

    public void ajouterInvitation(String autre) {
        if (!invitationsRecues.contains(autre)) {
            invitationsRecues.add(autre);
        }
    }

    public void retirerInvitation(String autre) {
        invitationsRecues.remove(autre);
    }

    public ArrayList<String> getInvitationsRecues() {
        return invitationsRecues;
    }

    public boolean aBloque(String autre) {
        return bloques.contains(autre);
    }

    public void bloquer(String autre) {
        if (!bloques.contains(autre)) {
            bloques.add(autre);
        }
    }

    public void debloquer(String autre) {
        bloques.remove(autre);
    }

    // ===================== BOÎTE AUX LETTRES =====================

    /** Dépose un message ; au-delà de la limite, le plus ancien est supprimé. */
    public void deposer(Message m, int limite) {
        if (boite.size() >= limite) {
            boite.remove(0);
        }
        boite.add(m);
    }

    /** Renvoie les messages non lus et les marque comme lus. */
    public ArrayList<Message> lireNonLus() {
        ArrayList<Message> nonLus = new ArrayList<>();
        for (Message m : boite) {
            if (!m.estLu()) {
                nonLus.add(m);
                m.marquerLu();
            }
        }
        return nonLus;
    }

    public int nombreMessages() {
        return boite.size();
    }

    /** Un ami a ouvert notre conversation : on garde au plus un accusé par ami. */
    public void ajouterVu(String ami) {
        if (!vusRecus.contains(ami)) {
            vusRecus.add(ami);
        }
    }

    public void retirerVu(String ami) {
        vusRecus.remove(ami);
    }

    /** Renvoie les accusés en attente et les efface. */
    public ArrayList<String> prendreVus() {
        ArrayList<String> copie = new ArrayList<>(vusRecus);
        vusRecus.clear();
        return copie;
    }
}
