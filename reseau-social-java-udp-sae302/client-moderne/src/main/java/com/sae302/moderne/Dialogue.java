package com.sae302.moderne;

import java.awt.*;
import java.awt.event.KeyEvent;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Boîtes de dialogue sombres, dans le style de l'application (saisie, information, confirmation). */
public final class Dialogue {

    private Dialogue() {
    }

    private static String resultat;

    /** Fenêtre modale : un titre, un texte, un contenu, et des boutons en bas. */
    private static JDialog fenetre(Component parent, String titre, String texte, JComponent contenu, JButton... boutons) {
        Window w = parent instanceof Window ? (Window) parent : (parent == null ? null : SwingUtilities.getWindowAncestor(parent));
        JDialog d = new JDialog(w, titre, Dialog.ModalityType.APPLICATION_MODAL);
        d.setUndecorated(true);

        JPanel corps = new JPanel(new BorderLayout(0, 14));
        corps.setBackground(Theme.FOND_CHAT);
        corps.setBorder(new EmptyBorder(22, 24, 16, 24));
        JPanel haut = new JPanel();
        haut.setOpaque(false);
        haut.setLayout(new BoxLayout(haut, BoxLayout.Y_AXIS));
        haut.add(Theme.etiquette(titre, Font.BOLD, 20f, Theme.TEXTE_FORT));
        if (texte != null) {
            haut.add(Box.createVerticalStrut(6));
            JTextArea t = new JTextArea(texte);
            t.setEditable(false);
            t.setFocusable(false);
            t.setLineWrap(true);
            t.setWrapStyleWord(true);
            t.setOpaque(false);
            t.setForeground(Theme.TEXTE);
            t.setFont(Theme.police(Font.PLAIN, 14.5f));
            t.setColumns(30);
            t.setAlignmentX(0);
            haut.add(t);
        }
        corps.add(haut, BorderLayout.NORTH);
        if (contenu != null) {
            corps.add(contenu, BorderLayout.CENTER);
        }

        JPanel bas = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bas.setBackground(Theme.FOND_LATERAL);
        bas.setBorder(new EmptyBorder(14, 16, 14, 16));
        for (JButton b : boutons) {
            bas.add(b);
        }

        JPanel tout = new JPanel(new BorderLayout());
        tout.setBorder(BorderFactory.createLineBorder(new Color(0x1A1B1E), 1));
        tout.add(corps, BorderLayout.CENTER);
        tout.add(bas, BorderLayout.SOUTH);
        d.setContentPane(tout);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.pack();
        d.setSize(Math.max(d.getWidth(), 440), d.getHeight());
        d.setLocationRelativeTo(w);
        return d;
    }

    private static Theme.Bouton annuler(JDialog[] d) {
        Theme.Bouton b = new Theme.Bouton("Annuler", null, null, Theme.TEXTE);
        b.addActionListener(e -> d[0].dispose());
        return b;
    }

    /** Demande un texte (ou un secret, masqué). Renvoie null si l'utilisateur annule. */
    public static String demander(Component parent, String titre, String question, boolean secret, String bouton) {
        resultat = null;
        JTextField champ = secret ? new Theme.ChampSecret() : new Theme.Champ("");
        JDialog[] d = new JDialog[1];
        Theme.Bouton ok = Theme.boutonPrincipal(bouton);
        Runnable valider = () -> {
            String v = secret ? new String(((JPasswordField) champ).getPassword()) : champ.getText();
            if (!v.trim().isEmpty()) {
                resultat = secret ? v : v.trim();
                d[0].dispose();
            }
        };
        ok.addActionListener(e -> valider.run());
        champ.addActionListener(e -> valider.run());
        d[0] = fenetre(parent, titre, question, champ, annuler(d), ok);
        SwingUtilities.invokeLater(champ::requestFocusInWindow);
        d[0].setVisible(true);
        return resultat;
    }

    public static void info(Component parent, String titre, String texte) {
        JDialog[] d = new JDialog[1];
        Theme.Bouton ok = Theme.boutonPrincipal("OK");
        ok.addActionListener(e -> d[0].dispose());
        d[0] = fenetre(parent, titre, texte, null, ok);
        d[0].getRootPane().setDefaultButton(ok);
        d[0].setVisible(true);
    }

    /** Demande une confirmation ; le bouton est rouge si l'action est dangereuse. */
    public static boolean confirmer(Component parent, String titre, String texte, String bouton) {
        resultat = null;
        JDialog[] d = new JDialog[1];
        Theme.Bouton oui = new Theme.Bouton(bouton, Theme.ROUGE, Theme.ROUGE.darker(), Color.WHITE);
        oui.addActionListener(e -> { resultat = "oui"; d[0].dispose(); });
        d[0] = fenetre(parent, titre, texte, null, annuler(d), oui);
        d[0].setVisible(true);
        return resultat != null;
    }
}
