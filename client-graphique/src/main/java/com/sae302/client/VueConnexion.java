package com.sae302.client;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

/**
 * VUE 1 : connexion / inscription. Une vue ne fait que de l'affichage :
 * le contrôleur branche les actions sur ses composants publics.
 */
public class VueConnexion extends JPanel {

    public final JTextField champServeur = new JTextField("127.0.0.1");
    public final JTextField champEmail = new JTextField();
    public final JPasswordField champMdp = new JPasswordField();
    public final JButton boutonInscription = new JButton("Créer un compte");
    public final JButton boutonConnexion = new JButton("Se connecter");
    public final JButton boutonAide = new JButton("Aide (commandes du serveur)");
    public final JLabel labelEtat = new JLabel(" ", SwingConstants.CENTER);

    public VueConnexion() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(30, 80, 30, 80));

        JLabel titre = new JLabel("NetSocial - Connexion", SwingConstants.CENTER);
        titre.setFont(titre.getFont().deriveFont(Font.BOLD, 22f));
        add(titre, BorderLayout.NORTH);

        JPanel formulaire = new JPanel(new GridLayout(3, 2, 8, 8));
        formulaire.add(new JLabel("Adresse du serveur :"));
        formulaire.add(champServeur);
        formulaire.add(new JLabel("Email :"));
        formulaire.add(champEmail);
        formulaire.add(new JLabel("Mot de passe (4 à 30 caractères) :"));
        formulaire.add(champMdp);
        JPanel centre = new JPanel(new BorderLayout());
        centre.add(formulaire, BorderLayout.NORTH);
        add(centre, BorderLayout.CENTER);

        JPanel bas = new JPanel(new GridLayout(3, 1, 5, 5));
        JPanel boutons = new JPanel(new GridLayout(1, 2, 10, 0));
        boutons.add(boutonInscription);
        boutons.add(boutonConnexion);
        bas.add(boutons);
        bas.add(boutonAide);
        bas.add(labelEtat);
        add(bas, BorderLayout.SOUTH);
    }

    public String getEmail() {
        return champEmail.getText().trim().toLowerCase();
    }

    public String getMotDePasse() {
        return new String(champMdp.getPassword());
    }

    public void afficherEtat(String texte) {
        labelEtat.setText(texte);
    }
}
