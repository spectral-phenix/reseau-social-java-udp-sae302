package com.sae302.moderne;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/**
 * Le CONTRÔLEUR : il réagit aux clics (gauche et droit), envoie les requêtes au serveur,
 * range les réponses dans le modèle et redessine les vues.
 * Même protocole et mêmes règles que le client graphique d'origine : seule l'interface change.
 */
public class Controleur {

    private static final int PERIODE_LECTURE_MS = 10000;
    private static final String SUJET = "Message";      // le protocole demande un sujet ; l'interface n'en affiche pas

    private final Modele modele = new Modele();
    private ReseauUDP reseau;

    private final JFrame fenetre = new JFrame("NetSocial");
    private final CardLayout cartes = new CardLayout();
    private final JPanel conteneur = new JPanel(cartes);
    private final VueConnexion vueConnexion = new VueConnexion();
    private final VuePrincipale vue = new VuePrincipale(modele);

    /** Lecture automatique toutes les 10 s : un minuteur Swing, donc aucun thread créé. */
    private final Timer minuteur = new Timer(PERIODE_LECTURE_MS, e -> tick());

    /** Conversation ouverte : email d'un ami, "#groupe", "TOUS", ou null. */
    private String ouverte = null;
    private boolean majListesEnCours = false;

    public Controleur() {
        conteneur.add(vueConnexion, "connexion");
        conteneur.add(vue, "principale");
        fenetre.setContentPane(conteneur);
        fenetre.setSize(1280, 760);
        fenetre.setMinimumSize(new Dimension(1000, 600));
        fenetre.setLocationRelativeTo(null);
        fenetre.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        brancherActions();
    }

    public void afficher() {
        fenetre.setVisible(true);
    }

    // ======================= BRANCHEMENTS =======================

    private void brancherActions() {
        vueConnexion.boutonConnexion.addActionListener(e -> connexion());
        vueConnexion.boutonInscription.addActionListener(e -> inscription());

        // Clic gauche : ouvrir la conversation. Clic droit : menu contextuel.
        vue.listeAmis.addListSelectionListener(e -> {
            Modele.Ami a = vue.listeAmis.getSelectedValue();
            if (!e.getValueIsAdjusting() && !majListesEnCours && a != null) {
                ouvrirConversation(a.email);
            }
        });
        vue.listeGroupes.addListSelectionListener(e -> {
            Modele.Groupe g = vue.listeGroupes.getSelectedValue();
            if (!e.getValueIsAdjusting() && !majListesEnCours && g != null) {
                ouvrirConversation("#" + g.nom);
            }
        });
        vue.listeAmis.addMouseListener(menuClicDroit(vue.listeAmis, true));
        vue.listeGroupes.addMouseListener(menuClicDroit(vue.listeGroupes, false));

        vue.boutonPlusAmis.addActionListener(e -> {
            JPopupMenu m = new JPopupMenu();
            m.add(Theme.element("Ajouter un ami…", false, this::inviter));
            m.add(Theme.element("Écrire à tous mes amis", false, () -> ouvrirConversation("TOUS")));
            m.show(vue.boutonPlusAmis, 0, vue.boutonPlusAmis.getHeight());
        });
        vue.boutonPlusGroupes.addActionListener(e -> creerGroupe());
        vue.boutonAnoAssocier.addActionListener(e -> anonymeAssocier());
        vue.boutonAnoEnvoyer.addActionListener(e -> anonymeEnvoyer());
        vue.boutonAnoLire.addActionListener(e -> anonymeLire());
        vue.champMessage.addActionListener(e -> envoyerMessage());

        vue.zoneUtilisateur.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                menuStatut().show(vue.zoneUtilisateur, 8, -118);
            }
        });
        vue.boutonReglages.addActionListener(e -> menuReglages().show(vue.boutonReglages, -200, -190));

        fenetre.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (modele.getEmail() != null) {
                    minuteur.stop();
                    envoyer("deconnexion");
                }
            }
        });
    }

    /** Clic droit sur une liste : on sélectionne la ligne sous la souris puis on ouvre son menu. */
    private MouseAdapter menuClicDroit(JList<?> liste, boolean amis) {
        return new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) { verifier(e); }
            @Override
            public void mouseReleased(MouseEvent e) { verifier(e); }

            private void verifier(MouseEvent e) {
                if (!e.isPopupTrigger()) {
                    return;
                }
                int i = liste.locationToIndex(e.getPoint());
                Rectangle r = i < 0 ? null : liste.getCellBounds(i, i);
                if (r == null || !r.contains(e.getPoint())) {
                    return;
                }
                Object v = liste.getModel().getElementAt(i);
                JPopupMenu m = amis ? menuAmi((Modele.Ami) v) : menuGroupe((Modele.Groupe) v);
                m.show(liste, e.getX(), e.getY());
            }
        };
    }

    private JPopupMenu menuAmi(Modele.Ami a) {
        JPopupMenu m = new JPopupMenu();
        m.add(Theme.element("Envoyer un message", false, () -> ouvrirConversation(a.email)));
        m.add(Theme.element("Voir les amis en commun", false, () -> amisCommuns(a.email)));
        JMenu groupes = new JMenu("Ajouter au groupe");
        for (Modele.Groupe g : modele.getGroupes()) {
            if (g.admin.equals(modele.getEmail()) && !g.membres.contains(a.email)) {
                groupes.add(Theme.element("#" + g.nom, false, () -> ajouterMembre(g.nom, a.email)));
            }
        }
        groupes.setEnabled(groupes.getItemCount() > 0);
        m.add(groupes);
        m.addSeparator();
        m.add(Theme.element("Retirer de mes amis", true, () -> retirerAmi(a.email)));
        m.add(Theme.element("Bloquer", true, () -> bloquer(a.email)));
        return m;
    }

    private JPopupMenu menuGroupe(Modele.Groupe g) {
        JPopupMenu m = new JPopupMenu();
        boolean admin = g.admin.equals(modele.getEmail());
        m.add(Theme.element("Ouvrir #" + g.nom, false, () -> ouvrirConversation("#" + g.nom)));
        JMenu ajouter = new JMenu("Ajouter un ami");
        JMenu retirer = new JMenu("Retirer un membre");
        if (admin) {
            for (Modele.Ami a : modele.getAmis()) {
                if (!g.membres.contains(a.email)) {
                    ajouter.add(Theme.element(a.email, false, () -> ajouterMembre(g.nom, a.email)));
                }
            }
            for (String membre : g.membres) {
                if (!membre.equals(modele.getEmail())) {
                    retirer.add(Theme.element(membre, true, () -> retirerMembre(g.nom, membre)));
                }
            }
        }
        ajouter.setEnabled(admin && ajouter.getItemCount() > 0);
        retirer.setEnabled(admin && retirer.getItemCount() > 0);
        m.add(ajouter);
        m.add(retirer);
        if (!admin) {
            JMenuItem info = new JMenuItem("Seul l'administrateur gère les membres");
            info.setEnabled(false);
            m.addSeparator();
            m.add(info);
        }
        return m;
    }

    private JPopupMenu menuStatut() {
        JPopupMenu m = new JPopupMenu();
        for (String s : new String[]{"EN_LIGNE", "ABSENT", "NE_PAS_DERANGER"}) {
            JMenuItem it = Theme.element(Theme.texteStatut(s), false, () -> changerStatut(s));
            it.setIcon(Theme.pastille(Theme.couleurStatut(s)));
            m.add(it);
        }
        return m;
    }

    private JPopupMenu menuReglages() {
        JPopupMenu m = new JPopupMenu();
        m.add(Theme.element("Changer le mot de passe…", false, this::changerMotDePasse));
        m.add(Theme.element("Bloquer quelqu'un…", false, () -> {
            String c = Dialogue.demander(fenetre, "Bloquer quelqu'un", "Email de la personne à bloquer (elle n'en sera pas informée) :", false, "Bloquer");
            if (c != null) {
                bloquer(c.toLowerCase());
            }
        }));
        m.add(Theme.element("Débloquer quelqu'un…", false, this::debloquer));
        m.addSeparator();
        m.add(Theme.element("Se déconnecter", false, this::deconnexion));
        m.add(Theme.element("Supprimer mon compte", true, this::supprimerCompte));
        return m;
    }

    // ======================= RÉSEAU =======================

    private String envoyer(String commande, String... params) {
        StringBuilder requete = new StringBuilder(modele.getEmail() + "," + commande);
        for (String p : params) {
            requete.append(",").append(p);
        }
        try {
            String reponse = reseau.requete(requete.toString());
            if (reponse == null) {
                toast("Le serveur ne répond pas.");
                return null;
            }
            boolean sansSession = commande.equals("inscription") || commande.equals("connexion");
            if (!sansSession && reponse.contains(",ERR,E08,")) {
                retourConnexion("Session fermée : ton compte est ouvert sur un autre appareil.", true);
                return null;
            }
            if (!sansSession && reponse.contains(",ERR,E07,")) {
                retourConnexion("Session expirée (ou serveur redémarré) : reconnecte-toi.", true);
                return null;
            }
            if (reponse.contains(",ERR,E25,")) {
                toast("Trop de requêtes : patiente quelques secondes.");
                return null;
            }
            return reponse;
        } catch (IOException ex) {
            toast("Erreur réseau : " + ex.getMessage());
            return null;
        }
    }

    private static boolean estOk(String r) {
        return r != null && r.split(",")[2].equals("OK");
    }

    /** "serveur,cmd,ERR,E09,deja ami" -> "deja ami (E09)" */
    private static String erreur(String r) {
        String[] t = r.split(",", 5);
        return t.length == 5 ? t[4] + " (" + t[3] + ")" : r;
    }

    private static String heure() {
        return LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    // ======================= CONNEXION =======================

    private boolean preparer() {
        String mdp = vueConnexion.getMotDePasse();
        if (vueConnexion.getEmail().isEmpty() || mdp.isEmpty()) {
            vueConnexion.afficherEtat("Remplis l'email et le mot de passe.", true);
            return false;
        }
        if (mdp.length() < 4 || mdp.length() > 30 || mdp.contains(",")) {
            vueConnexion.afficherEtat("Mot de passe : 4 à 30 caractères, sans virgule.", true);
            return false;
        }
        try {
            if (reseau != null) {
                reseau.fermer();
            }
            String hote = vueConnexion.champServeur.getText().trim();
            reseau = new ReseauUDP(hote.isEmpty() ? "127.0.0.1" : hote);
            return true;
        } catch (IOException ex) {
            vueConnexion.afficherEtat("Adresse de serveur invalide.", true);
            return false;
        }
    }

    private void inscription() {
        if (!preparer()) {
            return;
        }
        modele.setEmail(vueConnexion.getEmail());
        String r = envoyer("inscription", vueConnexion.getMotDePasse());
        modele.setEmail(null);
        if (r == null) {
            vueConnexion.afficherEtat("Le serveur ne répond pas.", true);
        } else if (estOk(r)) {
            vueConnexion.afficherEtat("Compte créé ! Tu peux te connecter.", false);
        } else {
            vueConnexion.afficherEtat("Inscription refusée : " + erreur(r), true);
        }
    }

    private void connexion() {
        if (!preparer()) {
            return;
        }
        modele.setEmail(vueConnexion.getEmail());
        String r = envoyer("connexion", vueConnexion.getMotDePasse());
        if (r == null || !estOk(r)) {
            modele.setEmail(null);
            vueConnexion.afficherEtat(r == null ? "Le serveur ne répond pas." : "Connexion refusée : " + erreur(r), true);
            return;
        }
        vueConnexion.champMdp.setText("");
        vueConnexion.afficherEtat(" ", false);
        modele.setStatut("EN_LIGNE");
        vue.setUtilisateur(modele.getEmail(), "EN_LIGNE");
        fenetre.setTitle("NetSocial — " + modele.getEmail());
        ouverte = null;
        vue.afficherAccueil();
        cartes.show(conteneur, "principale");
        modele.noterActivite(heure() + "  Connecté.");
        tick();
        minuteur.start();
    }

    private void deconnexion() {
        envoyer("deconnexion");
        retourConnexion("Tu es déconnecté.", false);
    }

    private void retourConnexion(String message, boolean erreur) {
        minuteur.stop();
        modele.reinitialiser();
        ouverte = null;
        vue.modeleAmis.clear();
        vue.modeleGroupes.clear();
        vueConnexion.afficherEtat(message, erreur);
        fenetre.setTitle("NetSocial");
        cartes.show(conteneur, "connexion");
    }

    private void supprimerCompte() {
        if (!Dialogue.confirmer(fenetre, "Supprimer mon compte",
                "Ton compte, tes amitiés et tes groupes seront supprimés. Cette action est définitive.", "Supprimer")) {
            return;
        }
        String mdp = Dialogue.demander(fenetre, "Supprimer mon compte", "Confirme avec ton mot de passe :", true, "Supprimer");
        if (mdp == null) {
            return;
        }
        String r = envoyer("suppression", mdp);
        if (estOk(r)) {
            retourConnexion("Compte supprimé.", false);
        } else if (r != null) {
            toast("Suppression refusée : " + erreur(r));
        }
    }

    private void changerMotDePasse() {
        String ancien = Dialogue.demander(fenetre, "Changer le mot de passe", "Mot de passe actuel :", true, "Suivant");
        if (ancien == null) {
            return;
        }
        String nouveau = Dialogue.demander(fenetre, "Changer le mot de passe", "Nouveau mot de passe (4 à 30 caractères, sans virgule) :", true, "Valider");
        if (nouveau == null) {
            return;
        }
        String r = envoyer("changer_mdp", ancien, nouveau);
        toast(estOk(r) ? "Mot de passe changé." : (r == null ? "Échec." : "Refusé : " + erreur(r)));
    }

    private void changerStatut(String statut) {
        String r = envoyer("statut", statut);
        if (estOk(r)) {
            modele.setStatut(statut);
            vue.setUtilisateur(modele.getEmail(), statut);
            toast("Statut : " + Theme.texteStatut(statut));
        }
    }

    // ======================= LECTURE PÉRIODIQUE =======================

    /** Toutes les 10 s : nouveaux messages, puis les listes (amis, invitations, groupes). */
    private void tick() {
        if (modele.getEmail() == null) {
            return;
        }
        lecture();
        if (modele.getEmail() != null) {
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
        for (int i = 1; i < lignes.length; i++) {           // ligne 0 = "serveur,lecture,OK,n"
            String[] m = lignes[i].split(",", 5);           // type,origine,destinataire,sujet,corps
            if (m.length < 5) {
                continue;
            }
            String type = m[0], origine = m[1], dest = m[2], sujet = m[3], corps = m[4];
            if (type.equals("VU")) {
                modele.marquerVu(origine);
            } else if (type.equals("MESSAGE")) {
                String cle = dest.startsWith("#") ? dest : origine;
                modele.ajouter(cle, new Modele.Message(origine, heure(), sujet, corps, false, dest.equals("TOUS")));
                if (cle.equals(ouverte)) {
                    if (!cle.startsWith("#")) {
                        envoyer("vu", cle);
                    }
                } else {
                    modele.ajouterNonLu(cle);
                    if (!silencieux) {
                        toast((cle.startsWith("#") ? cle + " · " : "") + origine.split("@")[0] + " : " + corps);
                    }
                }
                modele.noterActivite(heure() + "  Message de " + origine.split("@")[0] + (cle.startsWith("#") ? " dans " + cle : ""));
            } else {
                modele.noterActivite(heure() + "  " + corps);    // INVITATION, ACCEPTATION, GROUPE, ANONYME
                if (!silencieux) {
                    toast(corps);
                }
            }
        }
        if (ouverte != null) {
            vue.afficherFil(modele.fil(ouverte));
        }
    }

    private void rafraichirListes() {
        String r = envoyer("liste_amis");
        if (estOk(r)) {
            modele.chargerAmis(r);
        }
        r = envoyer("invitations");
        if (estOk(r)) {
            modele.chargerInvitations(r);
        }
        r = envoyer("liste_groupes");
        if (estOk(r)) {
            modele.chargerGroupes(r);
        }
        majVues();
    }

    /** Recopie le modèle dans les listes de la vue, en gardant la conversation ouverte sélectionnée. */
    private void majVues() {
        majListesEnCours = true;
        vue.modeleAmis.clear();
        for (Modele.Ami a : modele.getAmis()) {
            vue.modeleAmis.addElement(a);
        }
        vue.modeleGroupes.clear();
        for (Modele.Groupe g : modele.getGroupes()) {
            vue.modeleGroupes.addElement(g);
        }
        vue.listeAmis.clearSelection();
        vue.listeGroupes.clearSelection();
        if (ouverte != null) {
            for (int i = 0; i < vue.modeleAmis.size(); i++) {
                if (vue.modeleAmis.get(i).email.equals(ouverte)) {
                    vue.listeAmis.setSelectedIndex(i);
                }
            }
            for (int i = 0; i < vue.modeleGroupes.size(); i++) {
                if (("#" + vue.modeleGroupes.get(i).nom).equals(ouverte)) {
                    vue.listeGroupes.setSelectedIndex(i);
                }
            }
        }
        majListesEnCours = false;
        vue.majTitresSections();
        majEntete();
        Modele.Groupe g = (ouverte != null && ouverte.startsWith("#")) ? modele.getGroupe(ouverte.substring(1)) : null;
        vue.afficherDroite(modele.getInvitations(), g, modele.getActivite(), this::accepter, this::refuser);
    }

    // ======================= CONVERSATIONS =======================

    private void ouvrirConversation(String cle) {
        ouverte = cle;
        modele.effacerNonLus(cle);
        if (!cle.startsWith("#") && !cle.equals("TOUS")) {
            envoyer("vu", cle);                            // j'ouvre : mon ami aura sa coche « vu »
        }
        majVues();
        vue.afficherFil(modele.fil(cle));
        vue.champMessage.requestFocusInWindow();
    }

    private void majEntete() {
        if (ouverte == null) {
            vue.afficherAccueil();
        } else if (ouverte.equals("TOUS")) {
            vue.afficherEntete("*", "Tous mes amis", "Annonce envoyée à chacun de tes amis", "Écrire à tous mes amis");
        } else if (ouverte.startsWith("#")) {
            Modele.Groupe g = modele.getGroupe(ouverte.substring(1));
            vue.afficherEntete("#", ouverte.substring(1), g == null ? "" : "·  " + g.membres.size() + " membres",
                    "Envoyer un message dans " + ouverte);
        } else {
            Modele.Ami a = modele.getAmi(ouverte);
            vue.afficherEntete("@", ouverte.split("@")[0], "·  " + (a == null ? "n'est plus ton ami" : Theme.texteStatut(a.statut)),
                    "Envoyer un message à @" + ouverte.split("@")[0]);
        }
    }

    private void envoyerMessage() {
        String texte = vue.champMessage.getText().replace("\n", " ").trim();
        if (ouverte == null || texte.isEmpty()) {
            return;
        }
        if (texte.length() > 200) {
            toast("Message trop long : 200 caractères maximum.");
            return;
        }
        String r = ouverte.startsWith("#")
                ? envoyer("message_groupe", ouverte.substring(1), SUJET, texte)
                : envoyer("message", ouverte, SUJET, texte);
        if (estOk(r)) {
            modele.ajouter(ouverte, new Modele.Message(modele.getEmail(), heure(), SUJET, texte, true, false));
            vue.champMessage.setText("");
            vue.afficherFil(modele.fil(ouverte));
        } else if (r != null) {
            toast("Envoi refusé : " + erreur(r));
        }
    }

    // ======================= AMIS =======================

    private void inviter() {
        String ami = Dialogue.demander(fenetre, "Ajouter un ami", "Email de la personne à inviter :", false, "Envoyer l'invitation");
        if (ami == null) {
            return;
        }
        String r = envoyer("demande_ami", ami.toLowerCase());
        if (estOk(r)) {
            toast("Invitation envoyée à " + ami.toLowerCase());
            modele.noterActivite(heure() + "  Invitation envoyée à " + ami.toLowerCase());
            majVues();
        } else if (r != null) {
            toast("Invitation refusée : " + erreur(r));
        }
    }

    private void accepter(String inviteur) {
        repondre(inviteur, true);
    }

    private void refuser(String inviteur) {
        repondre(inviteur, false);
    }

    private void repondre(String inviteur, boolean accepter) {
        String r = envoyer(accepter ? "accepter_ami" : "refuser_ami", inviteur);
        if (estOk(r)) {
            String t = accepter ? inviteur.split("@")[0] + " est maintenant ton ami." : "Invitation de " + inviteur.split("@")[0] + " refusée.";
            toast(t);
            modele.noterActivite(heure() + "  " + t);
            rafraichirListes();
        } else if (r != null) {
            toast(erreur(r));
        }
    }

    private void amisCommuns(String ami) {
        String r = envoyer("amis_communs", ami);
        if (estOk(r)) {
            String[] c = Modele.donnees(r);
            Dialogue.info(fenetre, "Amis en commun avec " + ami.split("@")[0],
                    c.length == 0 ? "Vous n'avez aucun ami en commun." : String.join("\n", c));
        } else if (r != null) {
            toast(erreur(r));
        }
    }

    private void retirerAmi(String ami) {
        if (!Dialogue.confirmer(fenetre, "Retirer " + ami.split("@")[0],
                "Tu ne pourras plus échanger de messages privés avec " + ami + ".", "Retirer")) {
            return;
        }
        String r = envoyer("supprimer_ami", ami);
        if (estOk(r)) {
            if (ami.equals(ouverte)) {
                ouverte = null;
            }
            toast(ami.split("@")[0] + " a été retiré de tes amis.");
            rafraichirListes();
        } else if (r != null) {
            toast(erreur(r));
        }
    }

    private void bloquer(String cible) {
        if (!Dialogue.confirmer(fenetre, "Bloquer " + cible.split("@")[0],
                "Cette personne ne sera plus ton amie et ne pourra plus t'écrire. Elle n'en sera pas informée.", "Bloquer")) {
            return;
        }
        String r = envoyer("bloquer", cible);
        if (estOk(r)) {
            if (cible.equals(ouverte)) {
                ouverte = null;
            }
            toast(cible + " est bloqué.");
            rafraichirListes();
        } else if (r != null) {
            toast(erreur(r));
        }
    }

    private void debloquer() {
        String c = Dialogue.demander(fenetre, "Débloquer quelqu'un", "Email de la personne à débloquer :", false, "Débloquer");
        if (c == null) {
            return;
        }
        String r = envoyer("debloquer", c.toLowerCase());
        toast(estOk(r) ? c.toLowerCase() + " est débloqué." : (r == null ? "Échec." : erreur(r)));
    }

    // ======================= GROUPES =======================

    private void creerGroupe() {
        String nom = Dialogue.demander(fenetre, "Créer un groupe",
                "Nom du groupe (minuscules, chiffres, _ et -) :", false, "Créer");
        if (nom == null) {
            return;
        }
        String r = envoyer("creer_groupe", nom.toLowerCase());
        if (estOk(r)) {
            toast("Groupe #" + nom.toLowerCase() + " créé. Clic droit dessus pour ajouter des amis.");
            rafraichirListes();
            ouvrirConversation("#" + nom.toLowerCase());
        } else if (r != null) {
            toast("Création refusée : " + erreur(r));
        }
    }

    private void ajouterMembre(String groupe, String ami) {
        String r = envoyer("ajouter_membre", groupe, ami);
        if (estOk(r)) {
            toast(ami.split("@")[0] + " a rejoint #" + groupe);
            modele.noterActivite(heure() + "  " + ami.split("@")[0] + " ajouté à #" + groupe);
            rafraichirListes();
        } else if (r != null) {
            toast("Ajout refusé : " + erreur(r));
        }
    }

    private void retirerMembre(String groupe, String membre) {
        String r = envoyer("retirer_membre", groupe, membre);
        if (estOk(r)) {
            toast(membre.split("@")[0] + " a été retiré de #" + groupe);
            rafraichirListes();
        } else if (r != null) {
            toast("Retrait refusé : " + erreur(r));
        }
    }

    // ======================= ÉCHANGES ANONYMES =======================

    private void anonymeAssocier() {
        String code = Dialogue.demander(fenetre, "Échange anonyme", "Code secret convenu avec l'autre personne (il n'est jamais envoyé) :", true, "S'associer");
        if (code == null) {
            return;
        }
        String r = envoyer("anonyme_associer", Chiffrement.empreinte(code));
        if (r == null) {
            return;
        }
        if (r.endsWith("ASSOCIE")) {
            toast("Association anonyme établie.");
        } else if (r.endsWith("EN_ATTENTE")) {
            toast("En attente : l'autre personne doit saisir le même code dans les 60 secondes.");
        } else {
            toast("Association refusée : " + erreur(r));
        }
    }

    private void anonymeEnvoyer() {
        String code = Dialogue.demander(fenetre, "Message anonyme", "Code secret :", true, "Suivant");
        if (code == null) {
            return;
        }
        String texte = Dialogue.demander(fenetre, "Message anonyme", "Message (chiffré sur ton ordinateur avant l'envoi) :", false, "Envoyer");
        if (texte == null) {
            return;
        }
        if (texte.getBytes(StandardCharsets.UTF_8).length > 200) {
            toast("Message anonyme trop long.");
            return;
        }
        String r = envoyer("anonyme_message", Chiffrement.empreinte(code), Chiffrement.chiffrer(texte, code));
        toast(estOk(r) ? "Message anonyme envoyé (aucune copie n'est gardée)." : (r == null ? "Échec." : "Envoi refusé : " + erreur(r)));
    }

    private void anonymeLire() {
        String code = Dialogue.demander(fenetre, "Messages anonymes", "Code secret :", true, "Lire");
        if (code == null) {
            return;
        }
        String r = envoyer("anonyme_lecture", Chiffrement.empreinte(code));
        if (r == null) {
            return;
        }
        if (!estOk(r)) {
            toast("Lecture refusée : " + erreur(r));
            return;
        }
        String[] lignes = r.split("\n");
        if (lignes.length < 2) {
            Dialogue.info(fenetre, "Messages anonymes", "Aucun message en attente. Un message ne se lit qu'une fois.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < lignes.length; i++) {
            sb.append("• ").append(Chiffrement.dechiffrer(lignes[i], code)).append("\n");
        }
        sb.append("\nCes messages viennent d'être effacés du serveur.");
        Dialogue.info(fenetre, "Messages anonymes", sb.toString());
    }

    // ======================= NOTIFICATIONS =======================

    /** Petite bulle en bas à droite, qui disparaît toute seule après 3,5 s. */
    private void toast(String texte) {
        JLabel l = new JLabel(texte) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Theme.lisser(g);
                g.setColor(new Color(0x111214));
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g.setColor(Theme.ACCENT);
                g.fillRoundRect(0, 0, 5, getHeight(), 5, 5);
                g.dispose();
                super.paintComponent(g0);
            }
        };
        l.setForeground(Theme.TEXTE_FORT);
        l.setFont(Theme.police(Font.PLAIN, 14.5f));
        l.setBorder(new EmptyBorder(12, 18, 12, 18));
        Dimension d = l.getPreferredSize();
        int w = Math.min(d.width, 460);
        JLayeredPane couche = fenetre.getLayeredPane();
        int decalage = 0;
        for (Component c : couche.getComponentsInLayer(JLayeredPane.POPUP_LAYER)) {
            if ("toast".equals(c.getName())) {
                decalage += c.getHeight() + 8;
            }
        }
        l.setName("toast");
        l.setBounds(couche.getWidth() - w - 24, couche.getHeight() - d.height - 24 - decalage, w, d.height);
        couche.add(l, JLayeredPane.POPUP_LAYER);
        couche.repaint();
        Timer t = new Timer(3500, e -> {
            couche.remove(l);
            couche.repaint();
        });
        t.setRepeats(false);
        t.start();
    }
}
