package com.sae302.client;

import java.awt.CardLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.Timer;

/**
 * Le CONTRÔLEUR (C de MVC) : il réagit aux clics, envoie les requêtes au serveur,
 * range les réponses dans le modèle et met les vues à jour.
 */
public class Controleur {

    private static final int PERIODE_LECTURE_MS = 10000;   // lecture automatique toutes les 10 s

    private final Modele modele = new Modele();
    private ReseauUDP reseau;

    private final JFrame fenetre = new JFrame("NetSocial - SAE302");
    private final CardLayout cartes = new CardLayout();
    private final JPanel conteneur = new JPanel(cartes);
    private final VueConnexion vueConnexion = new VueConnexion();
    private final VueAccueil vueAccueil = new VueAccueil();
    private final VueConversation vueConversation = new VueConversation();

    /** Minuteur Swing : il appelle tick() dans le fil d'affichage, sans créer de thread. */
    private final Timer minuteur = new Timer(PERIODE_LECTURE_MS, e -> tick());

    /** Conversation affichée : email d'un ami, "#groupe", "TOUS", ou null. */
    private String conversationOuverte = null;

    /** Vrai pendant qu'on modifie la liste "statut" par programme (pour ne rien envoyer). */
    private boolean majStatutEnCours = false;

    public Controleur() {
        conteneur.add(vueConnexion, "connexion");
        conteneur.add(vueAccueil, "accueil");
        conteneur.add(vueConversation, "conversation");
        fenetre.setContentPane(conteneur);
        fenetre.setSize(1150, 620);
        fenetre.setLocationRelativeTo(null);
        fenetre.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        brancherActions();
    }

    public void afficher() {
        fenetre.setVisible(true);
    }

    // ======================= BRANCHEMENT DES BOUTONS =======================

    private void brancherActions() {
        vueConnexion.boutonInscription.addActionListener(e -> inscription());
        vueConnexion.boutonConnexion.addActionListener(e -> connexion());
        vueConnexion.champMdp.addActionListener(e -> connexion());
        vueConnexion.boutonAide.addActionListener(e -> aide());

        vueAccueil.choixStatut.addActionListener(e -> changerStatut());
        vueAccueil.boutonRafraichir.addActionListener(e -> tick());
        vueAccueil.boutonMotDePasse.addActionListener(e -> changerMotDePasse());
        vueAccueil.boutonDeconnexion.addActionListener(e -> deconnexion());
        vueAccueil.boutonSupprimerCompte.addActionListener(e -> supprimerCompte());
        vueAccueil.boutonDiscuter.addActionListener(e -> discuterAvecAmi());
        vueAccueil.boutonAmisCommuns.addActionListener(e -> amisCommuns());
        vueAccueil.boutonMessageTous.addActionListener(e -> ouvrirConversation("TOUS"));
        vueAccueil.boutonRetirerAmi.addActionListener(e -> retirerAmi());
        vueAccueil.boutonInviter.addActionListener(e -> inviter());
        vueAccueil.boutonBloquer.addActionListener(e -> bloquer(true));
        vueAccueil.boutonDebloquer.addActionListener(e -> bloquer(false));
        vueAccueil.boutonAccepter.addActionListener(e -> repondreInvitation(true));
        vueAccueil.boutonRefuser.addActionListener(e -> repondreInvitation(false));
        vueAccueil.boutonCreerGroupe.addActionListener(e -> creerGroupe());
        vueAccueil.boutonOuvrirGroupe.addActionListener(e -> ouvrirGroupe());
        vueAccueil.boutonAjouterMembre.addActionListener(e -> ajouterMembre());
        vueAccueil.boutonRetirerMembre.addActionListener(e -> retirerMembre());
        vueAccueil.boutonAnonymeAssocier.addActionListener(e -> anonymeAssocier());
        vueAccueil.boutonAnonymeEnvoyer.addActionListener(e -> anonymeEnvoyer());
        vueAccueil.boutonAnonymeLire.addActionListener(e -> anonymeLire());

        vueConversation.boutonEnvoyer.addActionListener(e -> envoyerMessage());
        vueConversation.champCorps.addActionListener(e -> envoyerMessage());
        vueConversation.boutonRetour.addActionListener(e -> {
            conversationOuverte = null;
            cartes.show(conteneur, "accueil");
        });

        fenetre.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (modele.getEmail() != null) {
                    envoyer("deconnexion");        // on prévient le serveur qu'on part
                }
                minuteur.stop();
            }
        });
    }

    // ======================= ENVOI D'UNE REQUÊTE =======================

    /**
     * Construit "email,commande,param1,..." et l'envoie. Gère au même endroit les cas
     * communs : serveur muet, session perdue (E07 / E08), flood (E25).
     */
    private String envoyer(String commande, String... params) {
        StringBuilder requete = new StringBuilder(modele.getEmail() + "," + commande);
        for (String p : params) {
            requete.append(",").append(p);
        }
        try {
            String reponse = reseau.requete(requete.toString());
            if (reponse == null) {
                notifier("Le serveur ne répond pas.");
                return null;
            }
            boolean sansSession = commande.equals("inscription") || commande.equals("connexion");
            if (!sansSession && reponse.contains(",ERR,E08,")) {
                retourEcranConnexion("Session fermée : votre compte est utilisé sur un autre client.");
                return null;
            }
            if (!sansSession && reponse.contains(",ERR,E07,")) {
                retourEcranConnexion("Session expirée ou serveur redémarré : reconnectez-vous.");
                return null;
            }
            if (reponse.contains(",ERR,E25,")) {
                notifier("Trop de requêtes : patientez quelques secondes.");
                return null;
            }
            return reponse;
        } catch (IOException ex) {
            notifier("Erreur réseau : " + ex.getMessage());
            return null;
        }
    }

    private boolean estOk(String reponse) {
        return reponse != null && reponse.split(",")[2].equals("OK");
    }

    /** "serveur,cmd,ERR,E09,deja ami" -> "E09 : deja ami" */
    private String texteErreur(String reponse) {
        String[] t = reponse.split(",", 5);
        return (t.length == 5) ? t[3] + " : " + t[4] : reponse;
    }

    // ======================= CONNEXION, INSCRIPTION, AIDE =======================

    private boolean preparerReseau() {
        try {
            if (reseau != null) {
                reseau.fermer();
            }
            reseau = new ReseauUDP(vueConnexion.champServeur.getText().trim());
            return true;
        } catch (IOException ex) {
            vueConnexion.afficherEtat("Adresse de serveur invalide.");
            return false;
        }
    }

    /** Vérifications faites AVANT d'envoyer (le serveur les refait de toute façon). */
    private boolean saisieValide() {
        String mdp = vueConnexion.getMotDePasse();
        if (vueConnexion.getEmail().isEmpty() || mdp.isEmpty()) {
            vueConnexion.afficherEtat("Remplissez l'email et le mot de passe.");
            return false;
        }
        if (mdp.length() < 4 || mdp.length() > 30 || mdp.contains(",")) {
            vueConnexion.afficherEtat("Mot de passe : 4 à 30 caractères, sans virgule.");
            return false;
        }
        return true;
    }

    private void inscription() {
        if (!saisieValide() || !preparerReseau()) {
            return;
        }
        modele.setEmail(vueConnexion.getEmail());
        String r = envoyer("inscription", vueConnexion.getMotDePasse());
        modele.setEmail(null);
        if (r == null) {
            vueConnexion.afficherEtat("Le serveur ne répond pas.");
        } else if (estOk(r)) {
            vueConnexion.afficherEtat("Compte créé ! Vous pouvez vous connecter.");
        } else {
            vueConnexion.afficherEtat("Inscription refusée - " + texteErreur(r));
        }
    }

    private void connexion() {
        if (!saisieValide() || !preparerReseau()) {
            return;
        }
        modele.setEmail(vueConnexion.getEmail());
        String r = envoyer("connexion", vueConnexion.getMotDePasse());
        if (r == null || !estOk(r)) {
            modele.setEmail(null);
            vueConnexion.afficherEtat(r == null ? "Le serveur ne répond pas." : "Connexion refusée - " + texteErreur(r));
            return;
        }
        vueConnexion.champMdp.setText("");
        vueConnexion.afficherEtat(" ");
        vueAccueil.labelUtilisateur.setText("Connecté : " + modele.getEmail());
        majStatutEnCours = true;                       // le serveur remet le statut à EN_LIGNE
        vueAccueil.choixStatut.setSelectedItem("EN_LIGNE");
        majStatutEnCours = false;
        modele.setStatut("EN_LIGNE");
        cartes.show(conteneur, "accueil");
        notifier("Bienvenue !");
        tick();
        minuteur.start();
    }

    private void aide() {
        if (!preparerReseau()) {
            return;
        }
        try {
            String r = reseau.requete("invite,aide");
            if (r == null) {
                vueConnexion.afficherEtat("Le serveur ne répond pas.");
                return;
            }
            afficherInfo("Commandes du serveur", String.join("\n", Modele.donnees(r)));
        } catch (IOException ex) {
            vueConnexion.afficherEtat("Erreur réseau : " + ex.getMessage());
        }
    }

    private void deconnexion() {
        envoyer("deconnexion");
        retourEcranConnexion("Vous êtes déconnecté.");
    }

    private void retourEcranConnexion(String message) {
        minuteur.stop();
        modele.reinitialiser();
        conversationOuverte = null;
        vueAccueil.modeleAmis.clear();
        vueAccueil.modeleInvitations.clear();
        vueAccueil.modeleGroupes.clear();
        vueConnexion.afficherEtat(message);
        cartes.show(conteneur, "connexion");
    }

    private void supprimerCompte() {
        String mdp = demanderCode("Supprimer mon compte", "Confirmez votre mot de passe pour SUPPRIMER votre compte :");
        if (mdp == null) {
            return;
        }
        String r = envoyer("suppression", mdp);
        if (estOk(r)) {
            retourEcranConnexion("Compte supprimé.");
        } else if (r != null) {
            notifier("Suppression refusée - " + texteErreur(r));
        }
    }

    private void changerMotDePasse() {
        String ancien = demanderCode("Mot de passe", "Mot de passe actuel :");
        if (ancien == null) {
            return;
        }
        String nouveau = demanderCode("Mot de passe", "Nouveau mot de passe (4 à 30 caractères, sans virgule) :");
        if (nouveau == null) {
            return;
        }
        if (nouveau.length() < 4 || nouveau.length() > 30 || nouveau.contains(",") || ancien.contains(",")) {
            notifier("Mot de passe : 4 à 30 caractères, sans virgule.");
            return;
        }
        String r = envoyer("changer_mdp", ancien, nouveau);
        if (estOk(r)) {
            notifier("Mot de passe changé.");
        } else if (r != null) {
            notifier("Changement refusé - " + texteErreur(r));
        }
    }

    private void changerStatut() {
        if (majStatutEnCours || modele.getEmail() == null) {
            return;
        }
        String valeur = (String) vueAccueil.choixStatut.getSelectedItem();
        String r = envoyer("statut", valeur);
        if (estOk(r)) {
            modele.setStatut(valeur);
            notifier("Statut : " + texteStatut(valeur));
        }
    }

    // ======================= LECTURE PÉRIODIQUE =======================

    /** Toutes les 10 s (et sur Rafraîchir) : nouveaux messages, puis les listes. */
    private void tick() {
        if (modele.getEmail() == null) {
            return;
        }
        lecture();
        if (modele.getEmail() != null) {        // la lecture a pu révéler une session perdue
            rafraichirListes();
        }
    }

    private void lecture() {
        String r = envoyer("lecture");
        if (!estOk(r)) {
            return;
        }
        boolean silencieux = modele.getStatut().equals("NE_PAS_DERANGER");
        String[] lignes = r.split("\n");
        for (int i = 1; i < lignes.length; i++) {          // ligne 0 = "serveur,lecture,OK,n"
            String[] m = lignes[i].split(",", 5);          // type,origine,destinataire,sujet,corps
            if (m.length < 5) {
                continue;
            }
            String type = m[0], origine = m[1], dest = m[2], sujet = m[3], corps = m[4];
            if (type.equals("VU")) {
                modele.marquerVu(origine);                 // coche sur mes messages envoyés à "origine"
            } else if (type.equals("MESSAGE")) {
                String cle = dest.startsWith("#") ? dest : origine;
                String prefixe = dest.equals("TOUS") ? "[à tous] " : "";
                modele.ajouterRecu(cle, heure() + " " + origine + " : " + prefixe + "[" + sujet + "] " + corps);
                if (cle.equals(conversationOuverte) && !cle.startsWith("#")) {
                    envoyer("vu", cle);                    // la conversation est ouverte : c'est vu
                }
                if (!silencieux) {
                    notifier("Nouveau message de " + origine + (dest.startsWith("#") ? " dans " + dest : ""));
                }
            } else if (!silencieux) {
                notifier(corps);                           // INVITATION, ACCEPTATION, GROUPE, ANONYME
            }
        }
        if (conversationOuverte != null) {
            vueConversation.afficherFil(modele.getFil(conversationOuverte));
        }
    }

    private void rafraichirListes() {
        String r = envoyer("liste_amis");
        if (estOk(r)) {
            modele.chargerAmis(r);
            vueAccueil.modeleAmis.clear();
            for (int i = 0; i < modele.nombreAmis(); i++) {
                vueAccueil.modeleAmis.addElement(modele.getAmi(i) + "   " + texteStatut(modele.getStatutAmi(i)));
            }
        }
        r = envoyer("invitations");
        if (estOk(r)) {
            modele.chargerInvitations(r);
            vueAccueil.modeleInvitations.clear();
            for (String inv : modele.getInvitations()) {
                vueAccueil.modeleInvitations.addElement(inv);
            }
        }
        r = envoyer("liste_groupes");
        if (estOk(r)) {
            modele.chargerGroupes(r);
            vueAccueil.modeleGroupes.clear();
            for (int i = 0; i < modele.nombreGroupes(); i++) {
                String admin = modele.getAdminGroupe(i).equals(modele.getEmail()) ? " (admin)" : "";
                vueAccueil.modeleGroupes.addElement("#" + modele.getGroupe(i) + admin
                        + " - " + modele.getTailleGroupe(i) + " membre(s)");
            }
        }
    }

    private String texteStatut(String statut) {
        switch (statut) {
            case "EN_LIGNE":        return "● en ligne";
            case "ABSENT":          return "◐ absent";
            case "NE_PAS_DERANGER": return "✖ ne pas déranger";
            default:                return "○ hors ligne";
        }
    }

    // ======================= AMIS ET BLOCAGES =======================

    /** Email de l'ami sélectionné dans la liste, ou null. */
    private String amiSelectionne() {
        int i = vueAccueil.listeAmis.getSelectedIndex();
        if (i < 0 || i >= modele.nombreAmis()) {
            notifier("Sélectionnez d'abord un ami.");
            return null;
        }
        return modele.getAmi(i);
    }

    private void inviter() {
        String ami = vueAccueil.champEmail.getText().trim().toLowerCase();
        if (ami.isEmpty()) {
            notifier("Tapez l'email de la personne à inviter.");
            return;
        }
        String r = envoyer("demande_ami", ami);
        if (estOk(r)) {
            notifier("Invitation envoyée à " + ami);
            vueAccueil.champEmail.setText("");
        } else if (r != null) {
            notifier("Invitation refusée - " + texteErreur(r));
        }
    }

    /** Bloque/débloque l'email tapé, ou à défaut l'ami sélectionné. */
    private void bloquer(boolean bloquer) {
        String cible = vueAccueil.champEmail.getText().trim().toLowerCase();
        if (cible.isEmpty()) {
            cible = amiSelectionne();
            if (cible == null) {
                return;
            }
        }
        String r = envoyer(bloquer ? "bloquer" : "debloquer", cible);
        if (estOk(r)) {
            notifier(cible + (bloquer ? " est bloqué (il n'en est pas informé)." : " est débloqué."));
            vueAccueil.champEmail.setText("");
            rafraichirListes();
        } else if (r != null) {
            notifier(texteErreur(r));
        }
    }

    private void repondreInvitation(boolean accepter) {
        String inviteur = vueAccueil.listeInvitations.getSelectedValue();
        if (inviteur == null) {
            notifier("Sélectionnez d'abord une invitation.");
            return;
        }
        String r = envoyer(accepter ? "accepter_ami" : "refuser_ami", inviteur);
        if (estOk(r)) {
            notifier(accepter ? inviteur + " est maintenant votre ami." : "Invitation refusée.");
            rafraichirListes();
        } else if (r != null) {
            notifier(texteErreur(r));
        }
    }

    private void discuterAvecAmi() {
        String ami = amiSelectionne();
        if (ami != null) {
            ouvrirConversation(ami);
        }
    }

    private void amisCommuns() {
        String ami = amiSelectionne();
        if (ami == null) {
            return;
        }
        String r = envoyer("amis_communs", ami);
        if (estOk(r)) {
            String[] communs = Modele.donnees(r);
            afficherInfo("Profil de " + ami, communs.length == 0
                    ? "Aucun ami en commun avec " + ami + "."
                    : "Amis en commun avec " + ami + " :\n" + String.join("\n", communs));
        } else if (r != null) {
            notifier(texteErreur(r));
        }
    }

    private void retirerAmi() {
        String ami = amiSelectionne();
        if (ami == null) {
            return;
        }
        String r = envoyer("supprimer_ami", ami);
        if (estOk(r)) {
            notifier(ami + " a été retiré de vos amis.");
            rafraichirListes();
        } else if (r != null) {
            notifier(texteErreur(r));
        }
    }

    // ======================= GROUPES =======================

    private String groupeSelectionne() {
        int i = vueAccueil.listeGroupes.getSelectedIndex();
        if (i < 0 || i >= modele.nombreGroupes()) {
            notifier("Sélectionnez d'abord un groupe.");
            return null;
        }
        return modele.getGroupe(i);
    }

    private void creerGroupe() {
        String nom = vueAccueil.champNomGroupe.getText().trim().toLowerCase();
        if (nom.isEmpty()) {
            return;
        }
        String r = envoyer("creer_groupe", nom);
        if (estOk(r)) {
            notifier("Groupe #" + nom + " créé.");
            vueAccueil.champNomGroupe.setText("");
            rafraichirListes();
        } else if (r != null) {
            notifier("Création refusée - " + texteErreur(r));
        }
    }

    private void ouvrirGroupe() {
        String g = groupeSelectionne();
        if (g != null) {
            ouvrirConversation("#" + g);
        }
    }

    private void ajouterMembre() {
        String g = groupeSelectionne();
        if (g == null) {
            return;
        }
        String ami = amiSelectionne();
        if (ami == null) {
            return;
        }
        String r = envoyer("ajouter_membre", g, ami);
        if (estOk(r)) {
            notifier(ami + " ajouté au groupe #" + g);
            rafraichirListes();
        } else if (r != null) {
            notifier("Ajout refusé - " + texteErreur(r));
        }
    }

    private void retirerMembre() {
        String g = groupeSelectionne();
        String membre = vueAccueil.champMembre.getText().trim().toLowerCase();
        if (g == null || membre.isEmpty()) {
            return;
        }
        String r = envoyer("retirer_membre", g, membre);
        if (estOk(r)) {
            notifier(membre + " retiré du groupe #" + g);
            vueAccueil.champMembre.setText("");
            rafraichirListes();
        } else if (r != null) {
            notifier("Retrait refusé - " + texteErreur(r));
        }
    }

    // ======================= CONVERSATIONS =======================

    private void ouvrirConversation(String cle) {
        conversationOuverte = cle;
        String titre;
        if (cle.equals("TOUS")) {
            titre = "Message à tous mes amis";
        } else if (cle.startsWith("#")) {
            titre = "Groupe " + cle;
        } else {
            titre = "Conversation avec " + cle;
            envoyer("vu", cle);                    // j'ouvre la conversation : l'ami aura sa coche
        }
        vueConversation.labelTitre.setText(titre);
        vueConversation.afficherFil(modele.getFil(cle));
        cartes.show(conteneur, "conversation");
        vueConversation.champCorps.requestFocus();
    }

    private void envoyerMessage() {
        if (conversationOuverte == null) {
            return;                                // aucune conversation ouverte : rien à faire
        }
        String sujet = vueConversation.champSujet.getText().replace(",", " ").trim();
        String corps = vueConversation.champCorps.getText().replace("\n", " ").trim();
        if (corps.isEmpty()) {
            return;                                // champ vide (ou double-clic) : on n'envoie rien
        }
        if (corps.length() > 200) {
            notifier("Message trop long : 200 caractères maximum.");
            return;
        }
        if (sujet.isEmpty()) {
            sujet = "(sans sujet)";
        }
        String r;
        if (conversationOuverte.startsWith("#")) {
            r = envoyer("message_groupe", conversationOuverte.substring(1), sujet, corps);
        } else {
            r = envoyer("message", conversationOuverte, sujet, corps);
        }
        if (estOk(r)) {
            modele.ajouterEnvoye(conversationOuverte, heure() + " moi : [" + sujet + "] " + corps);
            vueConversation.champCorps.setText("");
        } else if (r != null) {
            notifier("Envoi refusé - " + texteErreur(r));
        }
        if (conversationOuverte != null) {
            vueConversation.afficherFil(modele.getFil(conversationOuverte));
        }
    }

    // ======================= ÉCHANGES ANONYMES =======================

    private void anonymeAssocier() {
        String code = demanderCode("Association anonyme", "Code commun convenu avec l'autre personne :");
        if (code == null) {
            return;
        }
        String r = envoyer("anonyme_associer", Chiffrement.empreinte(code));
        if (r == null) {
            return;
        }
        if (r.endsWith("ASSOCIE")) {
            notifier("Association anonyme établie.");
        } else if (r.endsWith("EN_ATTENTE")) {
            notifier("En attente : l'autre personne doit saisir le même code dans les 60 secondes.");
        } else {
            notifier("Association refusée - " + texteErreur(r));
        }
    }

    private void anonymeEnvoyer() {
        String code = demanderCode("Message anonyme", "Code commun :");
        if (code == null) {
            return;
        }
        String texte = demanderTexte("Message anonyme", "Message à envoyer (200 octets max) :");
        if (texte == null || texte.trim().isEmpty()) {
            return;
        }
        if (texte.getBytes(StandardCharsets.UTF_8).length > 200) {
            notifier("Message anonyme trop long.");
            return;
        }
        String r = envoyer("anonyme_message", Chiffrement.empreinte(code), Chiffrement.chiffrer(texte, code));
        if (estOk(r)) {
            notifier("Message anonyme envoyé (aucune copie n'est gardée).");
        } else if (r != null) {
            notifier("Envoi refusé - " + texteErreur(r));
        }
    }

    private void anonymeLire() {
        String code = demanderCode("Messages anonymes", "Code commun :");
        if (code == null) {
            return;
        }
        String r = envoyer("anonyme_lecture", Chiffrement.empreinte(code));
        if (r == null) {
            return;
        }
        if (!estOk(r)) {
            notifier("Lecture refusée - " + texteErreur(r));
            return;
        }
        String[] lignes = r.split("\n");
        if (lignes.length < 2) {
            afficherInfo("Messages anonymes", "Aucun message en attente (un message ne se lit qu'une fois).");
            return;
        }
        StringBuilder sb = new StringBuilder("Ces messages viennent d'être effacés du serveur :\n\n");
        for (int i = 1; i < lignes.length; i++) {
            sb.append("- ").append(Chiffrement.dechiffrer(lignes[i], code)).append("\n");
        }
        afficherInfo("Messages anonymes", sb.toString());
    }

    // ======================= BOÎTES DE DIALOGUE =======================
    // (protégées : un programme de test peut les remplacer pour éviter les fenêtres)

    /** Demande un secret (mot de passe, code) dans un champ masqué. null si annulé. */
    protected String demanderCode(String titre, String question) {
        JPasswordField champ = new JPasswordField(20);
        JPanel p = new JPanel(new GridLayout(2, 1));
        p.add(new JLabel(question));
        p.add(champ);
        int choix = JOptionPane.showConfirmDialog(fenetre, p, titre, JOptionPane.OK_CANCEL_OPTION);
        if (choix != JOptionPane.OK_OPTION || champ.getPassword().length == 0) {
            return null;
        }
        return new String(champ.getPassword());
    }

    protected String demanderTexte(String titre, String question) {
        return JOptionPane.showInputDialog(fenetre, question, titre, JOptionPane.PLAIN_MESSAGE);
    }

    protected void afficherInfo(String titre, String texte) {
        JTextArea zone = new JTextArea(texte, 10, 40);
        zone.setEditable(false);
        JOptionPane.showMessageDialog(fenetre, new JScrollPane(zone), titre, JOptionPane.INFORMATION_MESSAGE);
    }

    // ======================= OUTILS =======================

    private void notifier(String texte) {
        vueAccueil.notifier(heure() + "  " + texte);
    }

    private String heure() {
        return LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
    }
}
