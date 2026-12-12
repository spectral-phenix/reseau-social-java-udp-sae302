package com.sae302.moderne;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Le MODÈLE : les données du client (aucun affichage, aucun réseau).
 * Les conversations sont rangées par clé : l'email d'un ami, "#groupe" ou "TOUS".
 */
public class Modele {

    public static class Ami {
        public final String email;
        public final String statut;

        public Ami(String email, String statut) {
            this.email = email;
            this.statut = statut;
        }
    }

    public static class Groupe {
        public final String nom;
        public final String admin;
        public final List<String> membres;

        public Groupe(String nom, String admin, List<String> membres) {
            this.nom = nom;
            this.admin = admin;
            this.membres = membres;
        }
    }

    /** Un message affiché dans une conversation. */
    public static class Message {
        public final String auteur;
        public final String heure;
        public final String sujet;
        public final String texte;
        public final boolean deMoi;
        public final boolean aTous;
        public boolean vu;

        public Message(String auteur, String heure, String sujet, String texte, boolean deMoi, boolean aTous) {
            this.auteur = auteur;
            this.heure = heure;
            this.sujet = sujet;
            this.texte = texte;
            this.deMoi = deMoi;
            this.aTous = aTous;
        }
    }

    private String email;
    private String statut = "EN_LIGNE";
    private final List<Ami> amis = new ArrayList<>();
    private final List<String> invitations = new ArrayList<>();
    private final List<Groupe> groupes = new ArrayList<>();
    private final HashMap<String, List<Message>> conversations = new HashMap<>();
    private final HashMap<String, Integer> nonLus = new HashMap<>();
    private final List<String> activite = new ArrayList<>();

    // ---------- Session ----------
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }

    public void reinitialiser() {
        email = null;
        statut = "EN_LIGNE";
        amis.clear();
        invitations.clear();
        groupes.clear();
        conversations.clear();
        nonLus.clear();
        activite.clear();
    }

    // ---------- Réponses du serveur ----------

    /** Partie qui suit "OK," découpée sur les ";" (vide s'il n'y a rien). */
    public static String[] donnees(String reponse) {
        String[] t = reponse.split(",", 4);
        if (t.length < 4 || t[3].isEmpty()) {
            return new String[0];
        }
        return t[3].split(";");
    }

    /** serveur,liste_amis,OK,bob@mail.fr:EN_LIGNE;carol@mail.fr:HORS_LIGNE */
    public void chargerAmis(String reponse) {
        amis.clear();
        for (String m : donnees(reponse)) {
            String[] p = m.split(":");
            amis.add(new Ami(p[0], p.length > 1 ? p[1] : "HORS_LIGNE"));
        }
    }

    /** serveur,invitations,OK,alice@mail.fr;dave@mail.fr */
    public void chargerInvitations(String reponse) {
        invitations.clear();
        for (String m : donnees(reponse)) {
            invitations.add(m);
        }
    }

    /** serveur,liste_groupes,OK,projet:admin:m1/m2;... */
    public void chargerGroupes(String reponse) {
        groupes.clear();
        for (String m : donnees(reponse)) {
            String[] p = m.split(":");
            List<String> membres = new ArrayList<>();
            if (p.length > 2) {
                for (String x : p[2].split("/")) {
                    membres.add(x);
                }
            }
            groupes.add(new Groupe(p[0], p.length > 1 ? p[1] : "?", membres));
        }
    }

    public List<Ami> getAmis() { return amis; }
    public List<String> getInvitations() { return invitations; }
    public List<Groupe> getGroupes() { return groupes; }

    public Ami getAmi(String email) {
        for (Ami a : amis) {
            if (a.email.equals(email)) {
                return a;
            }
        }
        return null;
    }

    public Groupe getGroupe(String nom) {
        for (Groupe g : groupes) {
            if (g.nom.equals(nom)) {
                return g;
            }
        }
        return null;
    }

    // ---------- Conversations ----------

    public List<Message> fil(String cle) {
        return conversations.computeIfAbsent(cle, k -> new ArrayList<>());
    }

    public void ajouter(String cle, Message m) {
        fil(cle).add(m);
    }

    /** L'ami a ouvert notre conversation : tous mes messages envoyés sont vus. */
    public void marquerVu(String ami) {
        for (Message m : fil(ami)) {
            if (m.deMoi) {
                m.vu = true;
            }
        }
    }

    public int getNonLus(String cle) {
        return nonLus.getOrDefault(cle, 0);
    }

    public void ajouterNonLu(String cle) {
        nonLus.put(cle, getNonLus(cle) + 1);
    }

    public void effacerNonLus(String cle) {
        nonLus.remove(cle);
    }

    // ---------- Fil d'activité ----------

    public void noterActivite(String texte) {
        activite.add(0, texte);
        if (activite.size() > 40) {
            activite.remove(activite.size() - 1);
        }
    }

    public List<String> getActivite() { return activite; }
}
