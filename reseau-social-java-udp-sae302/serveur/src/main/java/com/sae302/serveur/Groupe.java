package com.sae302.serveur;

import java.util.ArrayList;

/**
 * Un groupe de discussion. Son créateur en est l'administrateur.
 * Les membres sont rangés par ordre d'arrivée : le premier après l'admin
 * est le plus ancien (utile pour transférer l'administration).
 */
public class Groupe {

    private final String nom;
    private String admin;
    private final ArrayList<String> membres = new ArrayList<>();   // admin compris

    public Groupe(String nom, String admin) {
        this.nom = nom;
        this.admin = admin;
        membres.add(admin);
    }

    public String getNom() {
        return nom;
    }

    public String getAdmin() {
        return admin;
    }

    public boolean estAdmin(String email) {
        return admin.equals(email);
    }

    public boolean estMembre(String email) {
        return membres.contains(email);
    }

    public int nombreMembres() {
        return membres.size();
    }

    public void ajouterMembre(String email) {
        if (!membres.contains(email)) {
            membres.add(email);
        }
    }

    /**
     * Retire un membre. Si c'était l'administrateur, le membre le plus ancien
     * restant le devient. Renvoie faux si le groupe est désormais vide.
     */
    public boolean retirerMembre(String email) {
        membres.remove(email);
        if (membres.isEmpty()) {
            return false;
        }
        if (admin.equals(email)) {
            admin = membres.get(0);
        }
        return true;
    }

    public ArrayList<String> getMembres() {
        return membres;
    }

    /** Ex : "projet:alice@mail.fr:alice@mail.fr/bob@mail.fr" */
    public String versProtocole() {
        return nom + ":" + admin + ":" + String.join("/", membres);
    }
}
