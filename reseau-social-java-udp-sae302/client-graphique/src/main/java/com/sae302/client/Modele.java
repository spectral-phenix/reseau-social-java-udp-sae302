package com.sae302.client;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Le MODÈLE (M de MVC) : les données que le client garde en mémoire,
 * et le découpage des réponses du serveur. Aucun affichage, aucun réseau ici.
 */
public class Modele {

    /** Une ligne d'une conversation. */
    private static class Ligne {
        final String texte;
        final boolean deMoi;     // message que j'ai envoyé ?
        boolean vu;              // l'ami l'a vu ? (seulement pour mes messages)

        Ligne(String texte, boolean deMoi) {
            this.texte = texte;
            this.deMoi = deMoi;
        }
    }

    private String email;                                         // null si non connecté
    private String statut = "EN_LIGNE";

    private final ArrayList<String> amis = new ArrayList<>();
    private final ArrayList<String> statutsAmis = new ArrayList<>();   // même ordre que "amis"
    private final ArrayList<String> invitations = new ArrayList<>();
    private final ArrayList<String> groupes = new ArrayList<>();
    private final ArrayList<String> adminsGroupes = new ArrayList<>();
    private final ArrayList<Integer> taillesGroupes = new ArrayList<>();

    /** Clé = email de l'ami, "#groupe" ou "TOUS". */
    private final HashMap<String, ArrayList<Ligne>> conversations = new HashMap<>();

    // ===================== SESSION =====================

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }

    public void reinitialiser() {
        email = null;
        statut = "EN_LIGNE";
        amis.clear();
        statutsAmis.clear();
        invitations.clear();
        groupes.clear();
        adminsGroupes.clear();
        taillesGroupes.clear();
        conversations.clear();
    }

    // ===================== CHARGEMENT DES RÉPONSES =====================

    /** "serveur,liste_amis,OK,bob@mail.fr:EN_LIGNE;carol@mail.fr:HORS_LIGNE" */
    public void chargerAmis(String reponse) {
        amis.clear();
        statutsAmis.clear();
        for (String morceau : donnees(reponse)) {
            String[] p = morceau.split(":");
            amis.add(p[0]);
            statutsAmis.add(p.length > 1 ? p[1] : "HORS_LIGNE");
        }
    }

    /** "serveur,invitations,OK,alice@mail.fr;dave@mail.fr" */
    public void chargerInvitations(String reponse) {
        invitations.clear();
        for (String morceau : donnees(reponse)) {
            invitations.add(morceau);
        }
    }

    /** "serveur,liste_groupes,OK,projet:admin:m1/m2;..." */
    public void chargerGroupes(String reponse) {
        groupes.clear();
        adminsGroupes.clear();
        taillesGroupes.clear();
        for (String morceau : donnees(reponse)) {
            String[] p = morceau.split(":");
            groupes.add(p[0]);
            adminsGroupes.add(p.length > 1 ? p[1] : "?");
            taillesGroupes.add(p.length > 2 ? p[2].split("/").length : 0);
        }
    }

    /** Partie qui suit "OK," découpée sur les ";" (tableau vide s'il n'y a rien). */
    public static String[] donnees(String reponse) {
        String[] t = reponse.split(",", 4);
        if (t.length < 4 || t[3].isEmpty()) {
            return new String[0];
        }
        return t[3].split(";");
    }

    // ===================== CONVERSATIONS =====================

    private ArrayList<Ligne> fil(String cle) {
        if (!conversations.containsKey(cle)) {
            conversations.put(cle, new ArrayList<>());
        }
        return conversations.get(cle);
    }

    public void ajouterRecu(String cle, String texte) {
        fil(cle).add(new Ligne(texte, false));
    }

    public void ajouterEnvoye(String cle, String texte) {
        fil(cle).add(new Ligne(texte, true));
    }

    /** L'ami a ouvert la conversation : tous mes messages envoyés sont vus. */
    public void marquerVu(String ami) {
        for (Ligne l : fil(ami)) {
            if (l.deMoi) {
                l.vu = true;
            }
        }
    }

    /** Le texte affiché : une coche après chacun de mes messages vus. */
    public String getFil(String cle) {
        StringBuilder sb = new StringBuilder();
        for (Ligne l : fil(cle)) {
            sb.append(l.texte);
            if (l.deMoi && l.vu) {
                sb.append("   ✓ vu");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    // ===================== ACCÈS AUX LISTES =====================

    public int nombreAmis() {
        return amis.size();
    }

    public String getAmi(int i) {
        return amis.get(i);
    }

    public String getStatutAmi(int i) {
        return statutsAmis.get(i);
    }

    public boolean estAmi(String email) {
        return amis.contains(email);
    }

    public ArrayList<String> getInvitations() {
        return invitations;
    }

    public int nombreGroupes() {
        return groupes.size();
    }

    public String getGroupe(int i) {
        return groupes.get(i);
    }

    public String getAdminGroupe(int i) {
        return adminsGroupes.get(i);
    }

    public int getTailleGroupe(int i) {
        return taillesGroupes.get(i);
    }
}
