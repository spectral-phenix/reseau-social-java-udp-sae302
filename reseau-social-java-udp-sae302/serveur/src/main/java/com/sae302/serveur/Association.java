package com.sae302.serveur;

import java.util.ArrayList;

/**
 * Une association anonyme entre deux utilisateurs, identifiée par l'empreinte
 * SHA-256 de leur code commun. Le serveur ne connaît jamais le code lui-même,
 * et ne stocke que des messages déjà chiffrés (en hexadécimal).
 */
public class Association {

    private final String empreinte;
    private final String membre1;
    private final String membre2;
    private final ArrayList<String> pourMembre1 = new ArrayList<>();   // messages chiffrés en attente
    private final ArrayList<String> pourMembre2 = new ArrayList<>();

    public Association(String empreinte, String membre1, String membre2) {
        this.empreinte = empreinte;
        this.membre1 = membre1;
        this.membre2 = membre2;
    }

    public String getEmpreinte() {
        return empreinte;
    }

    public boolean concerne(String email) {
        return membre1.equals(email) || membre2.equals(email);
    }

    /** Renvoie l'autre membre de l'association. */
    public String autre(String email) {
        return membre1.equals(email) ? membre2 : membre1;
    }

    /** Dépose un message chiffré pour le destinataire (au plus "limite" en attente). */
    public void deposerPour(String destinataire, String chiffre, int limite) {
        ArrayList<String> liste = destinataire.equals(membre1) ? pourMembre1 : pourMembre2;
        if (liste.size() >= limite) {
            liste.remove(0);
        }
        liste.add(chiffre);
    }

    /** Lecture unique : renvoie les messages en attente pour cet utilisateur, puis les efface. */
    public ArrayList<String> prendrePour(String email) {
        ArrayList<String> liste = email.equals(membre1) ? pourMembre1 : pourMembre2;
        ArrayList<String> copie = new ArrayList<>(liste);
        liste.clear();
        return copie;
    }
}
