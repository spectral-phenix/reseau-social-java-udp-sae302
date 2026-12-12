package com.sae302.client;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

/**
 * VUE 2 : l'accueil une fois connecté.
 * Haut : utilisateur, statut, boutons du compte. Centre : Amis | Invitations | Groupes.
 * Bas : échanges anonymes et barre de notifications.
 */
public class VueAccueil extends JPanel {

    // --- Haut ---
    public final JLabel labelUtilisateur = new JLabel();
    public final JComboBox<String> choixStatut = new JComboBox<>(new String[]{"EN_LIGNE", "ABSENT", "NE_PAS_DERANGER"});
    public final JButton boutonRafraichir = new JButton("Rafraîchir");
    public final JButton boutonMotDePasse = new JButton("Mot de passe");
    public final JButton boutonDeconnexion = new JButton("Déconnexion");
    public final JButton boutonSupprimerCompte = new JButton("Supprimer mon compte");

    // --- Amis ---
    public final DefaultListModel<String> modeleAmis = new DefaultListModel<>();
    public final JList<String> listeAmis = new JList<>(modeleAmis);
    public final JButton boutonDiscuter = new JButton("Discuter");
    public final JButton boutonAmisCommuns = new JButton("Amis en commun");
    public final JButton boutonMessageTous = new JButton("Message à TOUS");
    public final JButton boutonRetirerAmi = new JButton("Retirer cet ami");
    public final JTextField champEmail = new JTextField();
    public final JButton boutonInviter = new JButton("Inviter");
    public final JButton boutonBloquer = new JButton("Bloquer");
    public final JButton boutonDebloquer = new JButton("Débloquer");

    // --- Invitations ---
    public final DefaultListModel<String> modeleInvitations = new DefaultListModel<>();
    public final JList<String> listeInvitations = new JList<>(modeleInvitations);
    public final JButton boutonAccepter = new JButton("Accepter");
    public final JButton boutonRefuser = new JButton("Refuser");

    // --- Groupes ---
    public final DefaultListModel<String> modeleGroupes = new DefaultListModel<>();
    public final JList<String> listeGroupes = new JList<>(modeleGroupes);
    public final JButton boutonOuvrirGroupe = new JButton("Ouvrir le groupe");
    public final JButton boutonAjouterMembre = new JButton("Ajouter l'ami sélectionné");
    public final JTextField champMembre = new JTextField();
    public final JButton boutonRetirerMembre = new JButton("Retirer");
    public final JTextField champNomGroupe = new JTextField();
    public final JButton boutonCreerGroupe = new JButton("Créer");

    // --- Anonyme et notifications ---
    public final JButton boutonAnonymeAssocier = new JButton("S'associer avec un code");
    public final JButton boutonAnonymeEnvoyer = new JButton("Envoyer un message anonyme");
    public final JButton boutonAnonymeLire = new JButton("Lire mes messages anonymes");
    public final JLabel labelNotification = new JLabel(" ");

    public VueAccueil() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel haut = new JPanel(new BorderLayout());
        labelUtilisateur.setFont(labelUtilisateur.getFont().deriveFont(Font.BOLD, 15f));
        haut.add(labelUtilisateur, BorderLayout.WEST);
        JPanel boutonsHaut = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        boutonsHaut.add(new JLabel("Statut :"));
        boutonsHaut.add(choixStatut);
        boutonsHaut.add(boutonRafraichir);
        boutonsHaut.add(boutonMotDePasse);
        boutonsHaut.add(boutonDeconnexion);
        boutonsHaut.add(boutonSupprimerCompte);
        haut.add(boutonsHaut, BorderLayout.EAST);
        add(haut, BorderLayout.NORTH);

        JPanel colonnes = new JPanel(new GridLayout(1, 3, 10, 0));
        colonnes.add(colonneAmis());
        colonnes.add(colonneInvitations());
        colonnes.add(colonneGroupes());
        add(colonnes, BorderLayout.CENTER);

        JPanel bas = new JPanel(new BorderLayout(5, 5));
        JPanel anonyme = new JPanel(new GridLayout(1, 3, 8, 0));
        anonyme.setBorder(BorderFactory.createTitledBorder("Échanges anonymes chiffrés (le code n'est jamais affiché ni envoyé)"));
        anonyme.add(boutonAnonymeAssocier);
        anonyme.add(boutonAnonymeEnvoyer);
        anonyme.add(boutonAnonymeLire);
        bas.add(anonyme, BorderLayout.NORTH);
        labelNotification.setBorder(BorderFactory.createTitledBorder("Notifications"));
        bas.add(labelNotification, BorderLayout.SOUTH);
        add(bas, BorderLayout.SOUTH);
    }

    private JPanel colonneAmis() {
        JPanel p = new JPanel(new BorderLayout(5, 5));
        p.setBorder(BorderFactory.createTitledBorder("Mes amis (4 max)"));
        listeAmis.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        p.add(new JScrollPane(listeAmis), BorderLayout.CENTER);

        JPanel bas = new JPanel(new GridLayout(5, 1, 4, 4));
        bas.add(deux(boutonDiscuter, boutonAmisCommuns));
        bas.add(deux(boutonMessageTous, boutonRetirerAmi));
        bas.add(new JLabel("Email (inviter, bloquer, débloquer) :"));
        bas.add(champEmail);
        JPanel ligne = new JPanel(new GridLayout(1, 3, 4, 0));
        ligne.add(boutonInviter);
        ligne.add(boutonBloquer);
        ligne.add(boutonDebloquer);
        bas.add(ligne);
        p.add(bas, BorderLayout.SOUTH);
        return p;
    }

    private JPanel colonneInvitations() {
        JPanel p = new JPanel(new BorderLayout(5, 5));
        p.setBorder(BorderFactory.createTitledBorder("Invitations reçues"));
        listeInvitations.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        p.add(new JScrollPane(listeInvitations), BorderLayout.CENTER);
        p.add(deux(boutonAccepter, boutonRefuser), BorderLayout.SOUTH);
        return p;
    }

    private JPanel colonneGroupes() {
        JPanel p = new JPanel(new BorderLayout(5, 5));
        p.setBorder(BorderFactory.createTitledBorder("Mes groupes"));
        listeGroupes.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        p.add(new JScrollPane(listeGroupes), BorderLayout.CENTER);

        JPanel bas = new JPanel(new GridLayout(6, 1, 4, 4));
        bas.add(boutonOuvrirGroupe);
        bas.add(boutonAjouterMembre);
        bas.add(new JLabel("Retirer un membre (email) :"));
        bas.add(champEtBouton(champMembre, boutonRetirerMembre));
        bas.add(new JLabel("Nouveau groupe (nom) :"));
        bas.add(champEtBouton(champNomGroupe, boutonCreerGroupe));
        p.add(bas, BorderLayout.SOUTH);
        return p;
    }

    private JPanel deux(JButton a, JButton b) {
        JPanel p = new JPanel(new GridLayout(1, 2, 4, 0));
        p.add(a);
        p.add(b);
        return p;
    }

    private JPanel champEtBouton(JTextField champ, JButton bouton) {
        JPanel p = new JPanel(new BorderLayout(4, 0));
        p.add(champ, BorderLayout.CENTER);
        p.add(bouton, BorderLayout.EAST);
        return p;
    }

    public void notifier(String texte) {
        labelNotification.setText(texte);
    }
}
