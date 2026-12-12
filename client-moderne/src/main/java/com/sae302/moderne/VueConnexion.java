package com.sae302.moderne;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** VUE : l'écran de connexion (une carte centrée sur fond sombre). */
public class VueConnexion extends JPanel {

    public final Theme.Champ champEmail = new Theme.Champ("alice@mail.fr");
    public final Theme.ChampSecret champMdp = new Theme.ChampSecret();
    public final Theme.Champ champServeur = new Theme.Champ("127.0.0.1");
    public final Theme.Bouton boutonConnexion = Theme.boutonPrincipal("Se connecter");
    public final Theme.Bouton boutonInscription = new Theme.Bouton("Créer un compte", null, null, Theme.ACCENT);
    public final JLabel labelEtat = Theme.etiquette(" ", Font.PLAIN, 14f, Theme.TEXTE_DOUX);

    public VueConnexion() {
        super(new GridBagLayout());
        setBackground(Theme.FOND_APPLI);
        champServeur.setText("127.0.0.1");

        JPanel carte = new JPanel() {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Theme.lisser(g);
                g.setColor(Theme.FOND_CHAT);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                g.dispose();
            }
        };
        carte.setOpaque(false);
        carte.setLayout(new BoxLayout(carte, BoxLayout.Y_AXIS));
        carte.setBorder(new EmptyBorder(34, 36, 30, 36));

        JComponent logo = new JComponent() {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Theme.lisser(g);
                int d = 56, x = (getWidth() - d) / 2;
                g.setColor(Theme.ACCENT);
                g.fillOval(x, 0, d, d);
                g.setColor(Color.WHITE);
                g.setFont(Theme.police(Font.BOLD, 26f));
                FontMetrics fm = g.getFontMetrics();
                g.drawString("N", x + (d - fm.stringWidth("N")) / 2, (d - fm.getHeight()) / 2 + fm.getAscent());
                g.dispose();
            }
        };
        logo.setPreferredSize(new Dimension(380, 64));
        logo.setMaximumSize(new Dimension(1000, 64));

        JLabel titre = Theme.etiquette("Bienvenue sur NetSocial", Font.BOLD, 24f, Theme.TEXTE_FORT);
        JLabel sousTitre = Theme.etiquette("Connecte-toi pour retrouver tes amis.", Font.PLAIN, 15f, Theme.TEXTE_DOUX);
        for (JLabel l : new JLabel[]{titre, sousTitre}) {
            l.setAlignmentX(0);                                   // même alignement que les champs
            l.setHorizontalAlignment(SwingConstants.CENTER);      // texte centré sur toute la largeur
            l.setMaximumSize(new Dimension(Integer.MAX_VALUE, l.getPreferredSize().height));
        }
        logo.setAlignmentX(0);

        carte.add(logo);
        carte.add(Box.createVerticalStrut(6));
        carte.add(titre);
        carte.add(Box.createVerticalStrut(4));
        carte.add(sousTitre);
        carte.add(Box.createVerticalStrut(24));
        ajouterChamp(carte, "EMAIL", champEmail);
        ajouterChamp(carte, "MOT DE PASSE", champMdp);
        ajouterChamp(carte, "ADRESSE DU SERVEUR", champServeur);

        boutonConnexion.setAlignmentX(0);
        boutonConnexion.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        boutonConnexion.setPreferredSize(new Dimension(380, 44));
        carte.add(Box.createVerticalStrut(6));
        carte.add(boutonConnexion);

        JPanel ligne = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        ligne.setOpaque(false);
        ligne.setAlignmentX(0);
        ligne.add(Theme.etiquette("Pas encore de compte ?", Font.PLAIN, 14f, Theme.TEXTE_DOUX));
        boutonInscription.setFont(Theme.police(Font.BOLD, 14f));
        boutonInscription.setBorder(new EmptyBorder(6, 6, 6, 6));
        ligne.add(boutonInscription);
        carte.add(Box.createVerticalStrut(6));
        carte.add(ligne);

        labelEtat.setAlignmentX(0);
        carte.add(Box.createVerticalStrut(6));
        carte.add(labelEtat);

        add(carte);
        champMdp.addActionListener(e -> boutonConnexion.doClick());
    }

    private void ajouterChamp(JPanel carte, String nom, JTextField champ) {
        JLabel l = Theme.etiquette(nom, Font.BOLD, 12f, Theme.TEXTE_DOUX);
        l.setAlignmentX(0);
        champ.setAlignmentX(0);
        champ.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        champ.setPreferredSize(new Dimension(380, 42));
        carte.add(l);
        carte.add(Box.createVerticalStrut(6));
        carte.add(champ);
        carte.add(Box.createVerticalStrut(16));
    }

    public String getEmail() {
        return champEmail.getText().trim().toLowerCase();
    }

    public String getMotDePasse() {
        return new String(champMdp.getPassword());
    }

    /** Affiche un message sous le formulaire (rouge si c'est une erreur). */
    public void afficherEtat(String texte, boolean erreur) {
        labelEtat.setForeground(erreur ? Theme.ROUGE : Theme.VERT);
        labelEtat.setText(texte);
    }
}
