package com.sae302.moderne;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/**
 * Les couleurs, les polices et les petits composants dessinés à la main
 * (boutons arrondis, champs arrondis, avatars). Aucune logique ici : seulement l'apparence.
 */
public final class Theme {

    private Theme() {
    }

    // ---------- Couleurs (thème sombre) ----------
    public static final Color FOND_APPLI = new Color(0x1E1F22);
    public static final Color FOND_LATERAL = new Color(0x2B2D31);
    public static final Color FOND_CHAT = new Color(0x313338);
    public static final Color FOND_BARRE = new Color(0x232428);
    public static final Color FOND_CHAMP = new Color(0x383A40);
    public static final Color SURVOL = new Color(0x35373C);
    public static final Color SELECTION = new Color(0x404249);
    public static final Color TEXTE = new Color(0xDBDEE1);
    public static final Color TEXTE_FORT = new Color(0xF2F3F5);
    public static final Color TEXTE_DOUX = new Color(0x949BA4);
    public static final Color ACCENT = new Color(0xFF6B4A);
    public static final Color ACCENT_FONCE = new Color(0xE0553A);
    public static final Color VERT = new Color(0x23A55A);
    public static final Color JAUNE = new Color(0xF0B232);
    public static final Color ROUGE = new Color(0xF23F43);
    public static final Color GRIS = new Color(0x80848E);

    private static final Color[] AVATARS = {
        new Color(0x2A9D8F), new Color(0xE76F51), new Color(0x8E7CC3), new Color(0x3A86FF),
        new Color(0xF4A261), new Color(0x43AA8B), new Color(0xD1495B), new Color(0x577590)
    };

    private static final String FAMILLE = choisirPolice();

    private static String choisirPolice() {
        for (String f : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()) {
            if (f.equals("Segoe UI")) {
                return f;
            }
        }
        return "SansSerif";
    }

    public static Font police(int style, float taille) {
        return new Font(FAMILLE, style, 12).deriveFont(taille);
    }

    /** Couleur d'avatar stable pour un même nom. */
    public static Color couleurAvatar(String nom) {
        return AVATARS[Math.abs(nom.hashCode()) % AVATARS.length];
    }

    public static Color couleurStatut(String statut) {
        switch (statut == null ? "" : statut) {
            case "EN_LIGNE": return VERT;
            case "ABSENT": return JAUNE;
            case "NE_PAS_DERANGER": return ROUGE;
            default: return GRIS;
        }
    }

    public static String texteStatut(String statut) {
        switch (statut == null ? "" : statut) {
            case "EN_LIGNE": return "En ligne";
            case "ABSENT": return "Absent";
            case "NE_PAS_DERANGER": return "Ne pas déranger";
            default: return "Hors ligne";
        }
    }

    public static void lisser(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    /**
     * Dessine un avatar rond avec l'initiale, et une pastille de statut si statut != null.
     * "fondPastille" est la couleur du fond derrière (pour détourer la pastille).
     */
    public static void peindreAvatar(Graphics2D g, int x, int y, int d, String nom, String statut, Color fondPastille) {
        lisser(g);
        g.setColor(couleurAvatar(nom));
        g.fillOval(x, y, d, d);
        String initiale = nom.isEmpty() ? "?" : nom.substring(0, 1).toUpperCase();
        g.setColor(Color.WHITE);
        g.setFont(police(Font.BOLD, d * 0.45f));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(initiale, x + (d - fm.stringWidth(initiale)) / 2, y + (d - fm.getHeight()) / 2 + fm.getAscent());
        if (statut != null) {
            int p = Math.max(10, d * 2 / 5);
            int px = x + d - p + 2, py = y + d - p + 2;
            g.setColor(fondPastille);
            g.fillOval(px - 3, py - 3, p + 6, p + 6);
            g.setColor(couleurStatut(statut));
            g.fillOval(px, py, p, p);
        }
    }

    /** Petite icône ronde de couleur (pour les menus de statut). */
    public static Icon pastille(Color c) {
        return new Icon() {
            public void paintIcon(Component comp, Graphics g0, int x, int y) {
                Graphics2D g = (Graphics2D) g0.create();
                lisser(g);
                g.setColor(c);
                g.fillOval(x + 1, y + 1, 10, 10);
                g.dispose();
            }
            public int getIconWidth() { return 12; }
            public int getIconHeight() { return 12; }
        };
    }

    // ---------- Composants ----------

    /** Bouton plat arrondi avec effet de survol. */
    public static class Bouton extends JButton {
        private final Color fond, survol;
        private boolean dessus;

        public Bouton(String texte, Color fond, Color survol, Color couleurTexte) {
            super(texte);
            this.fond = fond;
            this.survol = survol;
            setForeground(couleurTexte);
            setFont(police(Font.BOLD, 14f));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(9, 16, 9, 16));
            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { dessus = true; repaint(); }
                public void mouseExited(MouseEvent e) { dessus = false; repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g0) {
            if (fond != null) {
                Graphics2D g = (Graphics2D) g0.create();
                lisser(g);
                g.setColor(dessus ? survol : fond);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g.dispose();
            }
            super.paintComponent(g0);
        }
    }

    public static Bouton boutonPrincipal(String texte) {
        return new Bouton(texte, ACCENT, ACCENT_FONCE, Color.WHITE);
    }

    /** Bouton discret (texte seul, fond au survol). */
    public static Bouton boutonDiscret(String texte) {
        Bouton b = new Bouton(texte, FOND_LATERAL, SURVOL, TEXTE_DOUX);
        b.setFont(police(Font.BOLD, 13f));
        b.setBorder(new EmptyBorder(6, 10, 6, 10));
        return b;
    }

    /** Petit bouton carré : "+" en texte, ou une icône dessinée ("reglages", "oui", "non"). */
    public static Bouton boutonIcone(String symbole, Color fond, Color survol, Color couleur) {
        boolean dessinee = symbole.equals("reglages") || symbole.equals("oui") || symbole.equals("non");
        Bouton b = new Bouton(dessinee ? "" : symbole, fond, survol, couleur);
        if (dessinee) {
            b.setIcon(new Icone(symbole, couleur, 16));
            b.setBorder(new EmptyBorder(6, 8, 6, 8));
        } else {
            b.setFont(police(Font.BOLD, 16f));
            b.setBorder(new EmptyBorder(2, 8, 2, 8));
        }
        return b;
    }

    /**
     * Icône dessinée avec Java2D (et non avec un caractère spécial comme ⚙ ou ✓,
     * que certaines polices de Windows n'ont pas : ils s'affichaient en rectangle vide).
     */
    public static class Icone implements Icon {
        private final String forme;
        private final Color couleur;
        private final int taille;

        public Icone(String forme, Color couleur, int taille) {
            this.forme = forme;
            this.couleur = couleur;
            this.taille = taille;
        }

        public int getIconWidth() { return taille; }
        public int getIconHeight() { return taille; }

        public void paintIcon(Component c, Graphics g0, int x, int y) {
            Graphics2D g = (Graphics2D) g0.create();
            lisser(g);
            g.translate(x, y);
            g.setColor(couleur);
            float t = taille;
            g.setStroke(new BasicStroke(Math.max(2f, t / 8f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (forme) {
                case "oui": // coche
                    g.draw(new java.awt.geom.Path2D.Float() {{
                        moveTo(t * 0.15f, t * 0.55f); lineTo(t * 0.40f, t * 0.80f); lineTo(t * 0.85f, t * 0.22f);
                    }});
                    break;
                case "non": // croix
                    g.draw(new java.awt.geom.Line2D.Float(t * 0.22f, t * 0.22f, t * 0.78f, t * 0.78f));
                    g.draw(new java.awt.geom.Line2D.Float(t * 0.78f, t * 0.22f, t * 0.22f, t * 0.78f));
                    break;
                case "reglages": { // engrenage : un disque, 8 dents, un trou au centre
                    float cx = t / 2f, cy = t / 2f;
                    java.awt.geom.Area roue = new java.awt.geom.Area(
                            new java.awt.geom.Ellipse2D.Float(cx - t * 0.32f, cy - t * 0.32f, t * 0.64f, t * 0.64f));
                    for (int i = 0; i < 8; i++) {
                        java.awt.geom.AffineTransform r = java.awt.geom.AffineTransform.getRotateInstance(Math.PI / 4 * i, cx, cy);
                        roue.add(new java.awt.geom.Area(r.createTransformedShape(
                                new java.awt.geom.Rectangle2D.Float(cx - t * 0.09f, 0, t * 0.18f, t * 0.25f))));
                    }
                    roue.subtract(new java.awt.geom.Area(
                            new java.awt.geom.Ellipse2D.Float(cx - t * 0.14f, cy - t * 0.14f, t * 0.28f, t * 0.28f)));
                    g.fill(roue);
                    break;
                }
                default:
                    break;
            }
            g.dispose();
        }
    }

    /** Champ de texte arrondi, avec un texte d'aide quand il est vide. */
    public static class Champ extends JTextField {
        private String aide;

        public Champ(String aide) {
            this.aide = aide;
            setOpaque(false);
            setForeground(TEXTE);
            setCaretColor(TEXTE_FORT);
            setFont(police(Font.PLAIN, 15f));
            setBorder(new EmptyBorder(10, 14, 10, 14));
        }

        public void setAide(String aide) {
            this.aide = aide;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            lisser(g);
            g.setColor(FOND_CHAMP);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            g.dispose();
            super.paintComponent(g0);
            if (getText().isEmpty() && aide != null) {
                Graphics2D h = (Graphics2D) g0.create();
                lisser(h);
                h.setColor(TEXTE_DOUX);
                h.setFont(getFont());
                Insets in = getInsets();
                h.drawString(aide, in.left, in.top + h.getFontMetrics().getAscent());
                h.dispose();
            }
        }
    }

    /** Champ mot de passe arrondi. */
    public static class ChampSecret extends JPasswordField {
        public ChampSecret() {
            setOpaque(false);
            setForeground(TEXTE);
            setCaretColor(TEXTE_FORT);
            setFont(police(Font.PLAIN, 15f));
            setBorder(new EmptyBorder(10, 14, 10, 14));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            lisser(g);
            g.setColor(FOND_CHAMP);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            g.dispose();
            super.paintComponent(g0);
        }
    }

    public static JLabel etiquette(String texte, int style, float taille, Color couleur) {
        JLabel l = new JLabel(texte);
        l.setFont(police(style, taille));
        l.setForeground(couleur);
        return l;
    }

    /** Barres de défilement fines et sombres. */
    public static void styliser(JScrollPane sp, Color fond) {
        sp.setBorder(null);
        sp.getViewport().setBackground(fond);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(8, 0));
        sp.getVerticalScrollBar().setUI(new javax.swing.plaf.basic.BasicScrollBarUI() {
            protected void configureScrollBarColors() {
                thumbColor = new Color(0x1A1B1E);
                trackColor = fond;
            }
            protected JButton createDecreaseButton(int o) { return zero(); }
            protected JButton createIncreaseButton(int o) { return zero(); }
            private JButton zero() {
                JButton b = new JButton();
                b.setPreferredSize(new Dimension(0, 0));
                return b;
            }
        });
    }

    /** Apparence des menus contextuels (clic droit) et des infobulles. */
    public static void installer() {
        UIManager.put("PopupMenu.background", new Color(0x111214));
        UIManager.put("PopupMenu.border", BorderFactory.createEmptyBorder(6, 6, 6, 6));
        UIManager.put("MenuItem.background", new Color(0x111214));
        UIManager.put("MenuItem.foreground", TEXTE);
        UIManager.put("MenuItem.selectionBackground", ACCENT);
        UIManager.put("MenuItem.selectionForeground", Color.WHITE);
        UIManager.put("MenuItem.font", police(Font.PLAIN, 14f));
        UIManager.put("MenuItem.border", BorderFactory.createEmptyBorder(6, 8, 6, 8));
        UIManager.put("MenuItem.acceleratorForeground", TEXTE_DOUX);
        UIManager.put("Menu.background", new Color(0x111214));
        UIManager.put("Menu.foreground", TEXTE);
        UIManager.put("Menu.selectionBackground", ACCENT);
        UIManager.put("Menu.selectionForeground", Color.WHITE);
        UIManager.put("Menu.font", police(Font.PLAIN, 14f));
        UIManager.put("Menu.border", BorderFactory.createEmptyBorder(6, 8, 6, 8));
        UIManager.put("Menu.opaque", true);
        UIManager.put("Separator.foreground", new Color(0x2E3035));
        UIManager.put("Separator.background", new Color(0x111214));
        UIManager.put("PopupMenuSeparator.foreground", new Color(0x2E3035));
        UIManager.put("PopupMenuSeparator.background", new Color(0x111214));
        UIManager.put("ToolTip.background", new Color(0x111214));
        UIManager.put("ToolTip.foreground", TEXTE_FORT);
        UIManager.put("ToolTip.font", police(Font.PLAIN, 13f));
        UIManager.put("ToolTip.border", BorderFactory.createEmptyBorder(6, 10, 6, 10));
    }

    /** Un élément de menu (rouge si c'est une action dangereuse). */
    public static JMenuItem element(String texte, boolean danger, Runnable action) {
        JMenuItem m = new JMenuItem(texte);
        m.setOpaque(true);
        if (danger) {
            m.setForeground(ROUGE);
        }
        m.addActionListener(e -> action.run());
        return m;
    }
}
