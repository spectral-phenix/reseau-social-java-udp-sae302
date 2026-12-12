package com.sae302.moderne;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;

/**
 * VUE : l'écran principal, en trois colonnes.
 * À gauche : amis, groupes, échanges anonymes et ma barre utilisateur.
 * Au centre : la conversation ouverte. À droite : invitations, membres du groupe, activité.
 * La vue ne parle jamais au serveur : le contrôleur la remplit.
 */
public class VuePrincipale extends JPanel {

    private final Modele modele;

    // ----- colonne de gauche -----
    public final DefaultListModel<Modele.Ami> modeleAmis = new DefaultListModel<>();
    public final JList<Modele.Ami> listeAmis = new JList<>(modeleAmis);
    public final DefaultListModel<Modele.Groupe> modeleGroupes = new DefaultListModel<>();
    public final JList<Modele.Groupe> listeGroupes = new JList<>(modeleGroupes);
    public final Theme.Bouton boutonPlusAmis = Theme.boutonIcone("+", Theme.FOND_LATERAL, Theme.SURVOL, Theme.TEXTE_DOUX);
    public final Theme.Bouton boutonPlusGroupes = Theme.boutonIcone("+", Theme.FOND_LATERAL, Theme.SURVOL, Theme.TEXTE_DOUX);
    public final Theme.Bouton boutonAnoAssocier = Theme.boutonDiscret("S'associer avec un code");
    public final Theme.Bouton boutonAnoEnvoyer = Theme.boutonDiscret("Envoyer un message anonyme");
    public final Theme.Bouton boutonAnoLire = Theme.boutonDiscret("Lire mes messages anonymes");
    private final JLabel titreAmis = section("AMIS");
    private final JLabel titreGroupes = section("GROUPES");
    public final JPanel zoneUtilisateur = new JPanel(new BorderLayout(10, 0));
    public final JLabel labelEmail = Theme.etiquette(" ", Font.BOLD, 14f, Theme.TEXTE_FORT);
    public final JLabel labelStatut = Theme.etiquette(" ", Font.PLAIN, 12.5f, Theme.TEXTE_DOUX);
    public final Theme.Bouton boutonReglages = Theme.boutonIcone("reglages", Theme.FOND_BARRE, Theme.SURVOL, Theme.TEXTE_DOUX);
    private final JComponent avatarMoi;
    private String monEmail = "?", monStatut = "EN_LIGNE";

    // ----- centre -----
    private final JLabel symbole = Theme.etiquette(" ", Font.BOLD, 22f, Theme.TEXTE_DOUX);
    public final JLabel labelTitre = Theme.etiquette(" ", Font.BOLD, 16f, Theme.TEXTE_FORT);
    public final JLabel labelSousTitre = Theme.etiquette(" ", Font.PLAIN, 13.5f, Theme.TEXTE_DOUX);
    private final CardLayout cartes = new CardLayout();
    private final JPanel centre = new JPanel(cartes);
    private final ListeMessages listeMessages = new ListeMessages();
    private final JScrollPane defilMessages = new JScrollPane(listeMessages);
    public final Theme.Champ champMessage = new Theme.Champ("Envoyer un message");
    private final JLabel labelBienvenue = Theme.etiquette(" ", Font.BOLD, 26f, Theme.TEXTE_FORT);

    // ----- colonne de droite -----
    private final JPanel droite = new JPanel();

    public VuePrincipale(Modele modele) {
        super(new BorderLayout());
        this.modele = modele;
        setBackground(Theme.FOND_CHAT);

        avatarMoi = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Theme.peindreAvatar((Graphics2D) g, 0, 4, 34, monEmail, monStatut, Theme.FOND_BARRE);
            }
        };
        avatarMoi.setPreferredSize(new Dimension(40, 42));

        add(colonneGauche(), BorderLayout.WEST);
        add(colonneCentre(), BorderLayout.CENTER);
        add(colonneDroite(), BorderLayout.EAST);
    }

    // =================== CONSTRUCTION ===================

    private static JLabel section(String texte) {
        JLabel l = Theme.etiquette(texte, Font.BOLD, 12f, Theme.TEXTE_DOUX);
        l.setBorder(new EmptyBorder(0, 6, 0, 0));
        return l;
    }

    private JPanel enTeteSection(JLabel titre, JButton plus) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(16, 8, 4, 8));
        p.add(titre, BorderLayout.WEST);
        if (plus != null) {
            p.add(plus, BorderLayout.EAST);
        }
        p.setAlignmentX(0);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
        return p;
    }

    private void preparerListe(JList<?> liste) {
        liste.setBackground(Theme.FOND_LATERAL);
        liste.setCellRenderer(new Cellule());
        liste.setFixedCellHeight(50);
        liste.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        liste.setAlignmentX(0);
        MouseAdapter survol = new MouseAdapter() {
            public void mouseMoved(MouseEvent e) {
                int i = liste.locationToIndex(e.getPoint());
                Rectangle r = i < 0 ? null : liste.getCellBounds(i, i);
                liste.putClientProperty("survol", (r != null && r.contains(e.getPoint())) ? i : -1);
                liste.repaint();
            }
            public void mouseExited(MouseEvent e) {
                liste.putClientProperty("survol", -1);
                liste.repaint();
            }
        };
        liste.addMouseMotionListener(survol);
        liste.addMouseListener(survol);
    }

    private JPanel colonneGauche() {
        JPanel gauche = new JPanel(new BorderLayout());
        gauche.setBackground(Theme.FOND_LATERAL);
        gauche.setPreferredSize(new Dimension(270, 0));

        JPanel entete = new JPanel(new BorderLayout());
        entete.setBackground(Theme.FOND_LATERAL);
        entete.setBorder(BorderFactory.createCompoundBorder(new MatteBorder(0, 0, 1, 0, new Color(0x1F2023)), new EmptyBorder(14, 16, 14, 16)));
        entete.add(Theme.etiquette("NetSocial", Font.BOLD, 17f, Theme.TEXTE_FORT), BorderLayout.WEST);
        gauche.add(entete, BorderLayout.NORTH);

        JPanel contenu = new JPanel();
        contenu.setBackground(Theme.FOND_LATERAL);
        contenu.setLayout(new BoxLayout(contenu, BoxLayout.Y_AXIS));
        boutonPlusAmis.setToolTipText("Ajouter un ami ou écrire à tous");
        boutonPlusGroupes.setToolTipText("Créer un groupe");
        preparerListe(listeAmis);
        preparerListe(listeGroupes);
        contenu.add(enTeteSection(titreAmis, boutonPlusAmis));
        contenu.add(listeAmis);
        contenu.add(enTeteSection(titreGroupes, boutonPlusGroupes));
        contenu.add(listeGroupes);
        contenu.add(enTeteSection(section("ÉCHANGES ANONYMES"), null));
        for (Theme.Bouton b : new Theme.Bouton[]{boutonAnoAssocier, boutonAnoEnvoyer, boutonAnoLire}) {
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setAlignmentX(0);
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
            JPanel ligne = new JPanel(new BorderLayout());
            ligne.setOpaque(false);
            ligne.setBorder(new EmptyBorder(0, 8, 2, 8));
            ligne.add(b);
            ligne.setAlignmentX(0);
            ligne.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            contenu.add(ligne);
        }
        contenu.add(Box.createVerticalGlue());
        JScrollPane sp = new JScrollPane(contenu);
        Theme.styliser(sp, Theme.FOND_LATERAL);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        gauche.add(sp, BorderLayout.CENTER);

        // Ma barre utilisateur, en bas
        zoneUtilisateur.setBackground(Theme.FOND_BARRE);
        zoneUtilisateur.setBorder(new EmptyBorder(8, 12, 8, 8));
        zoneUtilisateur.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        zoneUtilisateur.setToolTipText("Changer de statut");
        JPanel textes = new JPanel(new GridLayout(2, 1));
        textes.setOpaque(false);
        textes.add(labelEmail);
        textes.add(labelStatut);
        zoneUtilisateur.add(avatarMoi, BorderLayout.WEST);
        zoneUtilisateur.add(textes, BorderLayout.CENTER);
        boutonReglages.setToolTipText("Paramètres");
        zoneUtilisateur.add(boutonReglages, BorderLayout.EAST);
        gauche.add(zoneUtilisateur, BorderLayout.SOUTH);
        return gauche;
    }

    private JPanel colonneCentre() {
        JPanel c = new JPanel(new BorderLayout());
        c.setBackground(Theme.FOND_CHAT);

        JPanel entete = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        entete.setBackground(Theme.FOND_CHAT);
        entete.setBorder(BorderFactory.createCompoundBorder(new MatteBorder(0, 0, 1, 0, new Color(0x26282C)), new EmptyBorder(12, 8, 12, 8)));
        entete.add(symbole);
        entete.add(labelTitre);
        entete.add(labelSousTitre);
        c.add(entete, BorderLayout.NORTH);

        // Carte "accueil" (aucune conversation ouverte)
        JPanel accueil = new JPanel(new GridBagLayout());
        accueil.setBackground(Theme.FOND_CHAT);
        JPanel bloc = new JPanel();
        bloc.setOpaque(false);
        bloc.setLayout(new BoxLayout(bloc, BoxLayout.Y_AXIS));
        labelBienvenue.setAlignmentX(0.5f);
        bloc.add(labelBienvenue);
        bloc.add(Box.createVerticalStrut(18));
        for (String astuce : new String[]{
            "Clique sur un ami ou un groupe pour ouvrir la conversation.",
            "Clic droit sur un ami ou un groupe pour plus d'options.",
            "Le bouton + ajoute un ami ou crée un groupe.",
            "Clique sur ton nom, en bas à gauche, pour changer de statut."}) {
            JLabel l = Theme.etiquette("•  " + astuce, Font.PLAIN, 15f, Theme.TEXTE_DOUX);
            l.setAlignmentX(0.5f);
            bloc.add(l);
            bloc.add(Box.createVerticalStrut(8));
        }
        accueil.add(bloc);
        centre.add(accueil, "accueil");

        // Carte "chat"
        JPanel chat = new JPanel(new BorderLayout());
        chat.setBackground(Theme.FOND_CHAT);
        Theme.styliser(defilMessages, Theme.FOND_CHAT);
        defilMessages.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        chat.add(defilMessages, BorderLayout.CENTER);
        JPanel saisie = new JPanel(new BorderLayout());
        saisie.setBackground(Theme.FOND_CHAT);
        saisie.setBorder(new EmptyBorder(4, 16, 20, 16));
        champMessage.setFont(Theme.police(Font.PLAIN, 15.5f));
        champMessage.setBorder(new EmptyBorder(13, 16, 13, 16));
        saisie.add(champMessage);
        chat.add(saisie, BorderLayout.SOUTH);
        centre.add(chat, "chat");

        c.add(centre, BorderLayout.CENTER);
        return c;
    }

    private JComponent colonneDroite() {
        droite.setBackground(Theme.FOND_LATERAL);
        droite.setLayout(new BoxLayout(droite, BoxLayout.Y_AXIS));
        droite.setBorder(new EmptyBorder(4, 8, 12, 8));
        JScrollPane sp = new JScrollPane(droite);
        Theme.styliser(sp, Theme.FOND_LATERAL);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setPreferredSize(new Dimension(260, 0));
        return sp;
    }

    // =================== MISE À JOUR PAR LE CONTRÔLEUR ===================

    public void setUtilisateur(String email, String statut) {
        monEmail = email;
        monStatut = statut;
        labelEmail.setText(email);
        labelStatut.setText(Theme.texteStatut(statut));
        labelBienvenue.setText("Bienvenue, " + email.split("@")[0] + " !");
        avatarMoi.repaint();
    }

    public void majTitresSections() {
        titreAmis.setText("AMIS — " + modeleAmis.size() + " / 4");
        titreGroupes.setText("GROUPES — " + modeleGroupes.size());
    }

    /** Aucune conversation ouverte. */
    public void afficherAccueil() {
        symbole.setText(" ");
        labelTitre.setText("Accueil");
        labelSousTitre.setText(" ");
        cartes.show(centre, "accueil");
    }

    /** En-tête de la conversation ouverte. */
    public void afficherEntete(String sym, String titre, String sousTitre, String aideSaisie) {
        symbole.setText(sym);
        labelTitre.setText(titre);
        labelSousTitre.setText(sousTitre);
        champMessage.setAide(aideSaisie);
        cartes.show(centre, "chat");
    }

    public void afficherFil(List<Modele.Message> fil) {
        listeMessages.remplir(fil);
        SwingUtilities.invokeLater(() -> {
            JScrollBar b = defilMessages.getVerticalScrollBar();
            b.setValue(b.getMaximum());
        });
    }

    /** Colonne de droite : invitations, membres (si un groupe est ouvert), activité. */
    public void afficherDroite(List<String> invitations, Modele.Groupe groupe, List<String> activite,
                               Consumer<String> accepter, Consumer<String> refuser) {
        droite.removeAll();
        droite.add(enTeteSection(section("INVITATIONS — " + invitations.size()), null));
        if (invitations.isEmpty()) {
            droite.add(petitTexte("Aucune invitation en attente."));
        }
        for (String inv : invitations) {
            JPanel carte = new JPanel(new BorderLayout(8, 0)) {
                @Override
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    Theme.lisser(g);
                    g.setColor(Theme.FOND_CHAT);
                    g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                    g.dispose();
                }
            };
            carte.setOpaque(false);
            carte.setBorder(new EmptyBorder(10, 10, 10, 8));
            carte.add(avatar(inv, null, 32), BorderLayout.WEST);
            JPanel txt = new JPanel(new GridLayout(2, 1));
            txt.setOpaque(false);
            txt.add(Theme.etiquette(inv.split("@")[0], Font.BOLD, 14f, Theme.TEXTE_FORT));
            txt.add(Theme.etiquette("veut devenir ton ami", Font.PLAIN, 12f, Theme.TEXTE_DOUX));
            carte.add(txt, BorderLayout.CENTER);
            JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 4));
            btns.setOpaque(false);
            Theme.Bouton oui = Theme.boutonIcone("oui", Theme.FOND_LATERAL, Theme.VERT, Theme.VERT);
            Theme.Bouton non = Theme.boutonIcone("non", Theme.FOND_LATERAL, Theme.ROUGE, Theme.ROUGE);
            oui.setToolTipText("Accepter");
            non.setToolTipText("Refuser");
            oui.setName("accepter:" + inv);
            non.setName("refuser:" + inv);
            oui.addActionListener(e -> accepter.accept(inv));
            non.addActionListener(e -> refuser.accept(inv));
            btns.add(oui);
            btns.add(non);
            carte.add(btns, BorderLayout.EAST);
            carte.setAlignmentX(0);
            carte.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
            droite.add(carte);
            droite.add(Box.createVerticalStrut(6));
        }

        if (groupe != null) {
            droite.add(enTeteSection(section("MEMBRES — " + groupe.membres.size()), null));
            for (String m : groupe.membres) {
                JPanel ligne = new JPanel(new BorderLayout(10, 0));
                ligne.setOpaque(false);
                ligne.setBorder(new EmptyBorder(4, 8, 4, 8));
                Modele.Ami a = modele.getAmi(m);
                String st = m.equals(monEmail) ? monStatut : (a != null ? a.statut : null);
                ligne.add(avatar(m, st, 32), BorderLayout.WEST);
                JPanel txt = new JPanel(new GridLayout(2, 1));
                txt.setOpaque(false);
                txt.add(Theme.etiquette(m.split("@")[0] + (m.equals(monEmail) ? " (moi)" : ""), Font.BOLD, 14f, Theme.TEXTE));
                txt.add(Theme.etiquette(m.equals(groupe.admin) ? "Administrateur" : "Membre", Font.PLAIN, 12f,
                        m.equals(groupe.admin) ? Theme.JAUNE : Theme.TEXTE_DOUX));
                ligne.add(txt, BorderLayout.CENTER);
                ligne.setAlignmentX(0);
                ligne.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
                droite.add(ligne);
            }
        }

        droite.add(enTeteSection(section("ACTIVITÉ"), null));
        if (activite.isEmpty()) {
            droite.add(petitTexte("Rien pour l'instant."));
        }
        int n = 0;
        for (String a : activite) {
            if (n++ >= 12) {
                break;
            }
            droite.add(petitTexte(a));
        }
        droite.add(Box.createVerticalGlue());
        droite.revalidate();
        droite.repaint();
    }

    private JComponent petitTexte(String t) {
        JTextArea a = new JTextArea(t);
        a.setEditable(false);
        a.setFocusable(false);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setOpaque(false);
        a.setForeground(Theme.TEXTE_DOUX);
        a.setFont(Theme.police(Font.PLAIN, 13f));
        a.setBorder(new EmptyBorder(3, 8, 5, 8));
        a.setAlignmentX(0);
        a.setMaximumSize(new Dimension(244, 200));
        return a;
    }

    private static JComponent avatar(String nom, String statut, int d) {
        JComponent c = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Theme.peindreAvatar((Graphics2D) g, 0, (getHeight() - d) / 2, d, nom, statut, Theme.FOND_LATERAL);
            }
        };
        c.setPreferredSize(new Dimension(d + 4, d + 4));
        return c;
    }

    // =================== CELLULES DES LISTES ===================

    /** Une ligne de la liste des amis ou des groupes : avatar, nom, sous-titre, badge de non-lus. */
    private class Cellule extends JComponent implements ListCellRenderer<Object> {
        private String nom = "", sousTitre = "", statut, cle = "";
        private boolean groupe, choisi, survole;

        Cellule() {
            setPreferredSize(new Dimension(250, 50));
        }

        @Override
        public Component getListCellRendererComponent(JList<?> liste, Object v, int index, boolean sel, boolean focus) {
            Object s = liste.getClientProperty("survol");
            survole = s != null && (Integer) s == index;
            choisi = sel;
            if (v instanceof Modele.Ami) {
                Modele.Ami a = (Modele.Ami) v;
                groupe = false;
                nom = a.email.split("@")[0];
                sousTitre = Theme.texteStatut(a.statut);
                statut = a.statut;
                cle = a.email;
            } else {
                Modele.Groupe g = (Modele.Groupe) v;
                groupe = true;
                nom = g.nom;
                sousTitre = g.membres.size() + " membres" + (g.admin.equals(monEmail) ? " · admin" : "");
                statut = null;
                cle = "#" + g.nom;
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.lisser(g);
            int w = getWidth(), h = getHeight();
            if (choisi || survole) {
                g.setColor(choisi ? Theme.SELECTION : Theme.SURVOL);
                g.fillRoundRect(8, 3, w - 16, h - 6, 10, 10);
            }
            int nonLus = modele.getNonLus(cle);
            int d = 34, ax = 16, ay = (h - d) / 2;
            if (groupe) {
                g.setColor(Theme.couleurAvatar(nom));
                g.fillRoundRect(ax, ay, d, d, 12, 12);
                g.setColor(Color.WHITE);
                g.setFont(Theme.police(Font.BOLD, 17f));
                FontMetrics fm = g.getFontMetrics();
                g.drawString("#", ax + (d - fm.stringWidth("#")) / 2, ay + (d - fm.getHeight()) / 2 + fm.getAscent());
            } else {
                Theme.peindreAvatar(g, ax, ay, d, nom, statut, choisi ? Theme.SELECTION : (survole ? Theme.SURVOL : Theme.FOND_LATERAL));
            }
            boolean fort = choisi || nonLus > 0;
            g.setFont(Theme.police(fort ? Font.BOLD : Font.PLAIN, 15f));
            g.setColor(fort || survole ? Theme.TEXTE_FORT : Theme.TEXTE_DOUX);
            g.drawString(nom, ax + d + 12, h / 2 - 2);
            g.setFont(Theme.police(Font.PLAIN, 12f));
            g.setColor(Theme.TEXTE_DOUX);
            g.drawString(sousTitre, ax + d + 12, h / 2 + 14);
            if (nonLus > 0) {
                String n = String.valueOf(nonLus);
                g.setFont(Theme.police(Font.BOLD, 12f));
                int bw = Math.max(20, g.getFontMetrics().stringWidth(n) + 12);
                g.setColor(Theme.ROUGE);
                g.fillRoundRect(w - 20 - bw, h / 2 - 10, bw, 20, 20, 20);
                g.setColor(Color.WHITE);
                g.drawString(n, w - 20 - bw + (bw - g.getFontMetrics().stringWidth(n)) / 2, h / 2 + 5);
            }
            g.dispose();
        }
    }

    // =================== LES MESSAGES ===================

    /** Le fil de messages : il suit la largeur de la fenêtre pour que les textes passent à la ligne. */
    private class ListeMessages extends JPanel implements Scrollable {
        ListeMessages() {
            setBackground(Theme.FOND_CHAT);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(new EmptyBorder(16, 0, 12, 0));
        }

        void remplir(List<Modele.Message> fil) {
            removeAll();
            add(Box.createVerticalGlue());
            if (fil.isEmpty()) {
                JLabel l = Theme.etiquette("C'est le début de la conversation. Dis bonjour !", Font.PLAIN, 15f, Theme.TEXTE_DOUX);
                l.setBorder(new EmptyBorder(0, 20, 10, 0));
                l.setAlignmentX(0);
                add(l);
            }
            int dernierVu = -1;
            for (int i = 0; i < fil.size(); i++) {
                if (fil.get(i).deMoi && fil.get(i).vu) {
                    dernierVu = i;
                }
            }
            String auteurPrec = null;
            for (int i = 0; i < fil.size(); i++) {
                Modele.Message m = fil.get(i);
                boolean suite = m.auteur.equals(auteurPrec);
                add(ligne(m, suite));
                if (i == dernierVu) {
                    JLabel vu = Theme.etiquette("Vu", Font.BOLD, 12f, Theme.VERT);
                    vu.setIcon(new Theme.Icone("oui", Theme.VERT, 12));
                    vu.setIconTextGap(4);
                    vu.setBorder(new EmptyBorder(0, 72, 4, 0));
                    vu.setAlignmentX(0);
                    add(vu);
                }
                auteurPrec = m.auteur;
            }
            revalidate();
            repaint();
        }

        private JComponent ligne(Modele.Message m, boolean suite) {
            JPanel p = new JPanel(new BorderLayout(14, 0)) {
                @Override
                public Dimension getMaximumSize() {
                    return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
                }
            };
            p.setOpaque(false);
            p.setBorder(new EmptyBorder(suite ? 1 : 12, 18, 1, 24));
            JComponent av = new JComponent() {
                @Override
                protected void paintComponent(Graphics g) {
                    if (!suite) {
                        Theme.peindreAvatar((Graphics2D) g, 0, 2, 40, m.auteur, null, Theme.FOND_CHAT);
                    }
                }
            };
            av.setPreferredSize(new Dimension(40, suite ? 4 : 42));
            p.add(av, BorderLayout.WEST);

            JPanel droiteMsg = new JPanel();
            droiteMsg.setOpaque(false);
            droiteMsg.setLayout(new BoxLayout(droiteMsg, BoxLayout.Y_AXIS));
            if (!suite) {
                JPanel entete = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
                entete.setOpaque(false);
                JLabel nom = Theme.etiquette(m.deMoi ? "Moi" : m.auteur.split("@")[0], Font.BOLD, 15f,
                        m.deMoi ? Theme.ACCENT : Theme.couleurAvatar(m.auteur).brighter());
                entete.add(nom);
                entete.add(Theme.etiquette("   " + m.heure, Font.PLAIN, 12f, Theme.TEXTE_DOUX));
                if (m.aTous) {
                    entete.add(Theme.etiquette("   à tous ses amis", Font.BOLD, 12f, Theme.JAUNE));
                }
                entete.setAlignmentX(0);
                droiteMsg.add(entete);
            }
            String texte = m.texte;
            if (m.sujet != null && !m.sujet.isEmpty() && !m.sujet.equals("Message") && !m.sujet.equals("(sans sujet)")) {
                texte = "[" + m.sujet + "]  " + texte;
            }
            JTextArea t = new JTextArea(texte);
            t.setEditable(false);
            t.setLineWrap(true);
            t.setWrapStyleWord(true);
            t.setOpaque(false);
            t.setForeground(Theme.TEXTE);
            t.setFont(Theme.police(Font.PLAIN, 15f));
            t.setBorder(new EmptyBorder(2, 0, 0, 0));
            t.setAlignmentX(0);
            droiteMsg.add(t);
            p.add(droiteMsg, BorderLayout.CENTER);
            p.setAlignmentX(0);
            return p;
        }

        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height; }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height;
        }
    }
}
