package com.sae302.serveur;

/**
 * Un message stocké dans la boîte aux lettres d'un utilisateur.
 * Comme le demande le sujet : un type (l'action), une origine, un destinataire,
 * un sujet et un corps. Types utilisés : MESSAGE, INVITATION, ACCEPTATION, GROUPE, ANONYME.
 */
public class Message {

    private final String type;
    private final String origine;
    private final String destinataire;
    private final String sujet;
    private final String corps;
    private boolean lu = false;

    public Message(String type, String origine, String destinataire, String sujet, String corps) {
        this.type = type;
        this.origine = origine;
        this.destinataire = destinataire;
        this.sujet = sujet;
        this.corps = corps;
    }

    public boolean estLu() {
        return lu;
    }

    public void marquerLu() {
        lu = true;
    }

    /** Une ligne du protocole. Le corps est en dernier : il peut contenir des virgules. */
    public String versProtocole() {
        return type + "," + origine + "," + destinataire + "," + sujet + "," + corps;
    }
}
