package com.sae302.client;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * VUE 3 : une conversation (avec un ami, un groupe, ou TOUS).
 */
public class VueConversation extends JPanel {

    public final JLabel labelTitre = new JLabel();
    public final JButton boutonRetour = new JButton("< Retour");
    public final JTextArea zoneFil = new JTextArea();
    public final JTextField champSujet = new JTextField();
    public final JTextField champCorps = new JTextField();
    public final JButton boutonEnvoyer = new JButton("Envoyer");

    public VueConversation() {
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel haut = new JPanel(new BorderLayout());
        haut.add(boutonRetour, BorderLayout.WEST);
        labelTitre.setFont(labelTitre.getFont().deriveFont(Font.BOLD, 16f));
        labelTitre.setBorder(BorderFactory.createEmptyBorder(0, 15, 0, 0));
        haut.add(labelTitre, BorderLayout.CENTER);
        add(haut, BorderLayout.NORTH);

        zoneFil.setEditable(false);
        zoneFil.setLineWrap(true);
        zoneFil.setWrapStyleWord(true);
        add(new JScrollPane(zoneFil), BorderLayout.CENTER);

        JPanel bas = new JPanel(new BorderLayout(5, 5));
        JPanel etiquettes = new JPanel(new GridLayout(2, 1, 5, 5));
        etiquettes.add(new JLabel("Sujet :"));
        etiquettes.add(new JLabel("Message (200 max) :"));
        JPanel champs = new JPanel(new GridLayout(2, 1, 5, 5));
        champs.add(champSujet);
        champs.add(champCorps);
        bas.add(etiquettes, BorderLayout.WEST);
        bas.add(champs, BorderLayout.CENTER);
        bas.add(boutonEnvoyer, BorderLayout.EAST);
        add(bas, BorderLayout.SOUTH);
    }

    public void afficherFil(String texte) {
        zoneFil.setText(texte);
        zoneFil.setCaretPosition(zoneFil.getDocument().getLength());
    }
}
