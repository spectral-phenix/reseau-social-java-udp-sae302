package com.sae302.serveur;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * SAÉ302 (2026) - Serveur du réseau social. UDP, port 3333, sans thread.
 *
 * Requête : email,commande,param1,param2,...
 * Réponse : serveur,commande,OK[,données]   ou   serveur,commande,ERR,Exx,libellé
 * Le serveur répond TOUJOURS par un seul datagramme et ne parle jamais de lui-même.
 *
 * Lancement normal : java ServeurSocial
 * Lancement "test"  : java ServeurSocial test   (délais raccourcis à quelques secondes)
 */
public class ServeurSocial {

    // ======================= LIMITES DU SUJET =======================
    public static final int PORT = 3333;
    public static final int MAX_UTILISATEURS = 4;
    public static final int MAX_AMIS = 4;
    public static final int MAX_MESSAGES = 10;
    public static final int MAX_GROUPES = 4;
    public static final int MAX_MEMBRES = 4;
    public static final int MAX_ASSOCIATIONS = 4;
    public static final int MAX_SUJET = 40;
    public static final int MAX_CORPS = 200;
    public static final int TAILLE_MAX_DATAGRAMME = 4096;

    // ======================= PROTECTIONS (modifiables en mode test) =======================
    static long expirationSessionMs = 30000;    // session fermée après 30 s sans requête
    static long delaiAssociationMs = 60000;     // les 2 codes anonymes doivent arriver en 60 s
    static long dureeBlocageMs = 60000;         // compte bloqué 60 s après 5 échecs
    static long penaliteFloodMs = 5000;         // client ignoré 5 s après un flood
    static final int MAX_ECHECS = 5;
    static final int MAX_REQUETES_PAR_SECONDE = 20;

    // ======================= DONNÉES EN RAM =======================
    private final ArrayList<Utilisateur> utilisateurs = new ArrayList<>();
    private final ArrayList<Groupe> groupes = new ArrayList<>();
    private final ArrayList<Association> associations = new ArrayList<>();
    private final ArrayList<DemandeAnonyme> demandesAnonymes = new ArrayList<>();
    private final HashMap<String, CompteurFlood> compteurs = new HashMap<>();   // clé = "ip:port"

    private DatagramSocket socket;

    public static void main(String[] args) throws IOException {
        if (args.length > 0 && args[0].equals("test")) {
            expirationSessionMs = 6000;
            delaiAssociationMs = 3000;
            dureeBlocageMs = 3000;
            penaliteFloodMs = 2000;
            System.out.println("MODE TEST : delais raccourcis a quelques secondes");
        }
        new ServeurSocial().demarrer();
    }

    // ======================= BOUCLE PRINCIPALE =======================

    public void demarrer() throws IOException {
        socket = new DatagramSocket(PORT);
        System.out.println("Serveur social demarre sur le port UDP " + PORT);

        // Un octet de plus que le maximum autorisé : si le tampon est rempli, la requête était trop longue
        byte[] tampon = new byte[TAILLE_MAX_DATAGRAMME + 1];
        while (true) {
            DatagramPacket paquet = new DatagramPacket(tampon, tampon.length);
            socket.receive(paquet);
            long maintenant = System.currentTimeMillis();
            InetAddress adresse = paquet.getAddress();
            int port = paquet.getPort();
            String requete = new String(paquet.getData(), 0, paquet.getLength(), StandardCharsets.UTF_8);
            journal("<- " + adresse.getHostAddress() + ":" + port + "  " + abreger(requete));

            String reponse;
            if (paquet.getLength() > TAILLE_MAX_DATAGRAMME) {
                securite("datagramme trop long depuis " + adresse.getHostAddress() + ":" + port);
                reponse = erreur("?", "E01");
            } else {
                try {
                    reponse = traiter(requete, adresse, port, maintenant);
                } catch (Exception e) {            // le serveur ne doit jamais planter
                    journal("!! exception : " + e);
                    reponse = erreur("?", "E01");
                }
            }
            envoyer(reponse, adresse, port);
            journal("-> " + abreger(reponse.replace("\n", " | ")));
            afficherEtat();
        }
    }

    private void envoyer(String texte, InetAddress adresse, int port) throws IOException {
        byte[] octets = texte.getBytes(StandardCharsets.UTF_8);   // on compte des OCTETS
        socket.send(new DatagramPacket(octets, octets.length, adresse, port));
    }

    // ======================= AIGUILLAGE =======================

    private String traiter(String requete, InetAddress adresse, int port, long maintenant) {
        // 1. Anti-flood : on compte les requêtes de ce client (IP + port)
        String cle = adresse.getHostAddress() + ":" + port;
        CompteurFlood compteur = compteurs.get(cle);
        if (compteur == null) {
            compteur = new CompteurFlood();
            compteurs.put(cle, compteur);
        }
        int etatFlood = compteur.enregistrer(maintenant, MAX_REQUETES_PAR_SECONDE, penaliteFloodMs);
        if (etatFlood == 2) {
            securite("flood detecte depuis " + cle);
        }
        if (etatFlood != 0) {
            return erreur("?", "E25");
        }

        // 2. On ferme les sessions inactives depuis trop longtemps (sans thread : à chaque requête)
        expirerSessions(maintenant);

        // 3. Découpage : login / commande / reste
        String[] t = requete.trim().split(",", 3);
        if (t.length < 2) {
            securite("requete mal formee depuis " + cle);
            return erreur("?", "E01");
        }
        String email = t[0].trim().toLowerCase();
        String commande = t[1].trim().toLowerCase();
        String reste = (t.length == 3) ? t[2] : "";
        // On ne renvoie jamais une commande bizarre telle quelle dans la réponse
        if (!commande.matches("[a-z_]{1,20}")) {
            securite("commande invalide depuis " + cle);
            return erreur("?", "E02");
        }

        // 4. Commandes sans session
        switch (commande) {
            case "aide":        return aide();
            case "inscription": return inscription(email, reste);
            case "connexion":   return connexion(email, reste, adresse, port, maintenant);
            default:            break;
        }

        // 5. Toutes les autres demandent une session valide, ouverte depuis CE client
        Utilisateur u = chercherUtilisateur(email);
        if (u == null) {
            return erreur(commande, "E05");
        }
        if (!u.estConnecte()) {
            return erreur(commande, "E07");
        }
        if (!u.estMemeSession(adresse, port)) {
            securite("requete pour " + email + " depuis un autre client (" + cle + ")");
            return erreur(commande, "E08");
        }
        u.noterActivite(maintenant);

        switch (commande) {
            case "deconnexion":      return deconnexion(u);
            case "suppression":      return suppression(u, reste, maintenant);
            case "changer_mdp":      return changerMotDePasse(u, reste, maintenant);
            case "statut":           return statut(u, reste);
            case "demande_ami":      return demandeAmi(u, reste);
            case "accepter_ami":     return accepterAmi(u, reste);
            case "refuser_ami":      return refuserAmi(u, reste);
            case "supprimer_ami":    return supprimerAmi(u, reste);
            case "liste_amis":       return listeAmis(u);
            case "amis_communs":     return amisCommuns(u, reste);
            case "invitations":      return ok("invitations", String.join(";", u.getInvitationsRecues()));
            case "bloquer":          return bloquer(u, reste);
            case "debloquer":        return debloquer(u, reste);
            case "message":          return message(u, reste);
            case "lecture":          return lecture(u);
            case "vu":               return vu(u, reste);
            case "creer_groupe":     return creerGroupe(u, reste);
            case "ajouter_membre":   return ajouterMembre(u, reste);
            case "retirer_membre":   return retirerMembre(u, reste);
            case "message_groupe":   return messageGroupe(u, reste);
            case "liste_groupes":    return listeGroupes(u);
            case "anonyme_associer": return anonymeAssocier(u, reste, maintenant);
            case "anonyme_message":  return anonymeMessage(u, reste);
            case "anonyme_lecture":  return anonymeLecture(u, reste);
            default:                 return erreur(commande, "E02");
        }
    }

    /** Ferme toutes les sessions qui n'ont rien envoyé depuis plus de expirationSessionMs. */
    private void expirerSessions(long maintenant) {
        for (Utilisateur u : utilisateurs) {
            if (u.estExpiree(maintenant, expirationSessionMs)) {
                journal("session expiree : " + u.getEmail());
                u.deconnecter();
            }
        }
    }

    // ======================= COMPTES =======================

    private String aide() {
        return ok("aide", "aide;inscription;connexion;deconnexion;suppression;changer_mdp;statut;"
                + "demande_ami;accepter_ami;refuser_ami;supprimer_ami;liste_amis;amis_communs;invitations;"
                + "bloquer;debloquer;message;lecture;vu;creer_groupe;ajouter_membre;retirer_membre;"
                + "message_groupe;liste_groupes;anonyme_associer;anonyme_message;anonyme_lecture");
    }

    /** email,inscription,mdp */
    private String inscription(String email, String mdp) {
        if (!emailValide(email) || !motDePasseValide(mdp)) {
            return erreur("inscription", "E01");
        }
        if (chercherUtilisateur(email) != null) {
            return erreur("inscription", "E03");
        }
        if (utilisateurs.size() >= MAX_UTILISATEURS) {
            return erreur("inscription", "E04");
        }
        utilisateurs.add(new Utilisateur(email, mdp));
        return ok("inscription");
    }

    /** email,connexion,mdp */
    private String connexion(String email, String mdp, InetAddress adresse, int port, long maintenant) {
        Utilisateur u = chercherUtilisateur(email);
        if (u == null) {
            return erreur("connexion", "E05");
        }
        String probleme = verifierMotDePasse(u, mdp, maintenant);
        if (probleme != null) {
            return erreur("connexion", probleme);
        }
        // Double connexion : refusée tant que l'autre session est active
        // (une session inactive depuis 30 s a déjà été fermée par expirerSessions)
        if (u.estConnecte() && !u.estMemeSession(adresse, port)) {
            securite("double connexion refusee pour " + email);
            return erreur("connexion", "E23");
        }
        u.connecter(adresse, port, maintenant);
        return ok("connexion");
    }

    /**
     * Vérifie un mot de passe avec la protection anti-force brute.
     * Renvoie null si c'est bon, sinon le code d'erreur à renvoyer (E24 ou E06).
     */
    private String verifierMotDePasse(Utilisateur u, String mdp, long maintenant) {
        if (u.estBloqueTemporairement(maintenant)) {
            securite("tentative sur le compte bloque " + u.getEmail());
            return "E24";
        }
        if (!u.verifierMotDePasse(mdp)) {
            securite("mot de passe faux pour " + u.getEmail());
            if (u.noterEchec(maintenant, MAX_ECHECS, dureeBlocageMs)) {
                securite("compte " + u.getEmail() + " bloque " + dureeBlocageMs / 1000 + " s");
            }
            return "E06";
        }
        u.remettreEchecsAZero();
        return null;
    }

    private String deconnexion(Utilisateur u) {
        u.deconnecter();
        return ok("deconnexion");
    }

    /** email,suppression,mdp : efface le compte et toutes ses traces */
    private String suppression(Utilisateur u, String mdp, long maintenant) {
        String probleme = verifierMotDePasse(u, mdp, maintenant);
        if (probleme != null) {
            return erreur("suppression", probleme);
        }
        String email = u.getEmail();
        for (Utilisateur autre : utilisateurs) {
            autre.retirerAmi(email);
            autre.retirerInvitation(email);
            autre.debloquer(email);
            autre.retirerVu(email);
        }
        for (int i = groupes.size() - 1; i >= 0; i--) {            // à l'envers car on supprime
            Groupe g = groupes.get(i);
            if (g.estMembre(email) && !g.retirerMembre(email)) {
                groupes.remove(i);                                   // plus personne dans le groupe
            }
        }
        for (int i = associations.size() - 1; i >= 0; i--) {
            if (associations.get(i).concerne(email)) {
                associations.remove(i);
            }
        }
        for (int i = demandesAnonymes.size() - 1; i >= 0; i--) {
            if (demandesAnonymes.get(i).getEmail().equals(email)) {
                demandesAnonymes.remove(i);
            }
        }
        utilisateurs.remove(u);
        return ok("suppression");
    }

    /** email,changer_mdp,ancien,nouveau */
    private String changerMotDePasse(Utilisateur u, String reste, long maintenant) {
        String[] p = reste.split(",", -1);       // -1 : on garde les morceaux vides
        if (p.length != 2) {
            return erreur("changer_mdp", "E01"); // une virgule dans un mot de passe donne 3 morceaux
        }
        String probleme = verifierMotDePasse(u, p[0], maintenant);
        if (probleme != null) {
            return erreur("changer_mdp", probleme);
        }
        if (!motDePasseValide(p[1])) {
            return erreur("changer_mdp", "E01");
        }
        u.changerMotDePasse(p[1]);
        return ok("changer_mdp");
    }

    /** email,statut,EN_LIGNE|ABSENT|NE_PAS_DERANGER */
    private String statut(Utilisateur u, String reste) {
        String valeur = reste.trim().toUpperCase();
        if (!valeur.equals("EN_LIGNE") && !valeur.equals("ABSENT") && !valeur.equals("NE_PAS_DERANGER")) {
            return erreur("statut", "E01");
        }
        u.setStatut(valeur);
        return ok("statut", valeur);
    }

    // ======================= AMIS ET BLOCAGES =======================

    /** email,demande_ami,ami */
    private String demandeAmi(Utilisateur u, String reste) {
        String ami = reste.trim().toLowerCase();
        if (ami.equals(u.getEmail())) {
            return erreur("demande_ami", "E20");
        }
        Utilisateur cible = chercherUtilisateur(ami);
        if (cible == null) {
            return erreur("demande_ami", "E05");
        }
        if (u.estAmi(ami)) {
            return erreur("demande_ami", "E09");
        }
        if (u.aBloque(ami)) {
            return erreur("demande_ami", "E26");      // il faut d'abord le débloquer
        }
        if (cible.aBloque(u.getEmail())) {
            // Blocage discret : on répond comme si tout allait bien, mais rien n'est transmis
            return ok("demande_ami", ami);
        }
        if (cible.aInvitationDe(u.getEmail()) || u.aInvitationDe(ami)) {
            return erreur("demande_ami", "E10");
        }
        if (u.nombreAmis() >= MAX_AMIS || cible.nombreAmis() >= MAX_AMIS) {
            return erreur("demande_ami", "E12");
        }
        cible.ajouterInvitation(u.getEmail());
        cible.deposer(new Message("INVITATION", u.getEmail(), ami,
                "Demande d'ami", u.getEmail() + " veut devenir ton ami"), MAX_MESSAGES);
        return ok("demande_ami", ami);
    }

    /** email,accepter_ami,inviteur */
    private String accepterAmi(Utilisateur u, String reste) {
        String ami = reste.trim().toLowerCase();
        Utilisateur inviteur = chercherUtilisateur(ami);
        if (inviteur == null || !u.aInvitationDe(ami)) {
            return erreur("accepter_ami", "E11");
        }
        if (u.nombreAmis() >= MAX_AMIS || inviteur.nombreAmis() >= MAX_AMIS) {
            return erreur("accepter_ami", "E12");
        }
        u.ajouterAmi(ami);
        inviteur.ajouterAmi(u.getEmail());
        u.retirerInvitation(ami);
        inviteur.deposer(new Message("ACCEPTATION", u.getEmail(), ami,
                "Invitation acceptee", u.getEmail() + " a accepte ton invitation"), MAX_MESSAGES);
        return ok("accepter_ami", ami);
    }

    /** email,refuser_ami,inviteur (l'inviteur n'est pas prévenu) */
    private String refuserAmi(Utilisateur u, String reste) {
        String ami = reste.trim().toLowerCase();
        if (!u.aInvitationDe(ami)) {
            return erreur("refuser_ami", "E11");
        }
        u.retirerInvitation(ami);
        return ok("refuser_ami", ami);
    }

    /** email,supprimer_ami,ami (des deux côtés ; les groupes ne changent pas) */
    private String supprimerAmi(Utilisateur u, String reste) {
        String ami = reste.trim().toLowerCase();
        if (!u.estAmi(ami)) {
            return erreur("supprimer_ami", "E13");
        }
        retirerAmitie(u, ami);
        return ok("supprimer_ami", ami);
    }

    private void retirerAmitie(Utilisateur u, String ami) {
        u.retirerAmi(ami);
        u.retirerVu(ami);
        Utilisateur autre = chercherUtilisateur(ami);
        if (autre != null) {
            autre.retirerAmi(u.getEmail());
            autre.retirerVu(u.getEmail());
        }
    }

    /** -> serveur,liste_amis,OK,bob@mail.fr:EN_LIGNE;carol@mail.fr:HORS_LIGNE */
    private String listeAmis(Utilisateur u) {
        ArrayList<String> morceaux = new ArrayList<>();
        for (String ami : u.getAmis()) {
            Utilisateur a = chercherUtilisateur(ami);
            String etat = (a != null && a.estConnecte()) ? a.getStatut() : "HORS_LIGNE";
            morceaux.add(ami + ":" + etat);
        }
        return ok("liste_amis", String.join(";", morceaux));
    }

    /** email,amis_communs,ami : seulement si "ami" est mon ami */
    private String amisCommuns(Utilisateur u, String reste) {
        String ami = reste.trim().toLowerCase();
        Utilisateur autre = chercherUtilisateur(ami);
        if (autre == null || !u.estAmi(ami)) {
            return erreur("amis_communs", "E13");
        }
        ArrayList<String> communs = new ArrayList<>();
        for (String x : u.getAmis()) {
            if (!x.equals(ami) && autre.estAmi(x)) {
                communs.add(x);
            }
        }
        return ok("amis_communs", String.join(";", communs));
    }

    /** email,bloquer,utilisateur : blocage discret */
    private String bloquer(Utilisateur u, String reste) {
        String cible = reste.trim().toLowerCase();
        if (cible.equals(u.getEmail())) {
            return erreur("bloquer", "E20");
        }
        Utilisateur c = chercherUtilisateur(cible);
        if (c == null) {
            return erreur("bloquer", "E05");
        }
        u.bloquer(cible);
        retirerAmitie(u, cible);                  // bloquer retire aussi l'amitié
        u.retirerInvitation(cible);               // et les invitations dans les deux sens
        c.retirerInvitation(u.getEmail());
        return ok("bloquer", cible);
    }

    /** email,debloquer,utilisateur (l'amitié n'est pas recréée) */
    private String debloquer(Utilisateur u, String reste) {
        String cible = reste.trim().toLowerCase();
        u.debloquer(cible);
        return ok("debloquer", cible);
    }

    // ======================= MESSAGES =======================

    /** email,message,destinataire,sujet,corps (destinataire = un ami ou TOUS) */
    private String message(Utilisateur u, String reste) {
        String[] p = reste.split(",", 3);         // le corps (3e morceau) garde ses virgules
        if (p.length < 3) {
            return erreur("message", "E01");
        }
        String dest = p[0].trim().toLowerCase();
        String sujet = nettoyer(p[1], MAX_SUJET);
        String corps = nettoyer(p[2], MAX_CORPS);
        if (sujet.isEmpty() || corps.isEmpty()) {
            return erreur("message", "E01");
        }
        if (dest.equals("tous")) {
            for (String ami : u.getAmis()) {
                Utilisateur a = chercherUtilisateur(ami);
                if (a != null) {
                    a.deposer(new Message("MESSAGE", u.getEmail(), "TOUS", sujet, corps), MAX_MESSAGES);
                }
            }
            return ok("message", String.valueOf(u.nombreAmis()));
        }
        Utilisateur cible = chercherUtilisateur(dest);
        if (cible == null) {
            return erreur("message", "E05");
        }
        if (!u.estAmi(dest)) {
            return erreur("message", "E13");
        }
        cible.deposer(new Message("MESSAGE", u.getEmail(), dest, sujet, corps), MAX_MESSAGES);
        return ok("message", "1");
    }

    /** email,lecture : messages non lus + accusés de lecture, sur plusieurs lignes */
    private String lecture(Utilisateur u) {
        ArrayList<Message> nonLus = u.lireNonLus();
        ArrayList<String> vus = u.prendreVus();
        StringBuilder sb = new StringBuilder(ok("lecture", String.valueOf(nonLus.size() + vus.size())));
        for (Message m : nonLus) {
            sb.append("\n").append(m.versProtocole());
        }
        for (String ami : vus) {
            sb.append("\n").append("VU,").append(ami).append(",").append(u.getEmail()).append(",Lu,messages lus");
        }
        return sb.toString();
    }

    /** email,vu,ami : j'ai ouvert la conversation avec cet ami */
    private String vu(Utilisateur u, String reste) {
        String ami = reste.trim().toLowerCase();
        Utilisateur a = chercherUtilisateur(ami);
        if (a == null || !u.estAmi(ami)) {
            return erreur("vu", "E13");
        }
        a.ajouterVu(u.getEmail());
        return ok("vu");
    }

    // ======================= GROUPES =======================

    /** email,creer_groupe,nom */
    private String creerGroupe(Utilisateur u, String reste) {
        String nom = reste.trim().toLowerCase();
        if (!nom.matches("[a-z0-9_-]{1,20}")) {
            return erreur("creer_groupe", "E01");
        }
        if (chercherGroupe(nom) != null) {
            return erreur("creer_groupe", "E14");
        }
        if (groupes.size() >= MAX_GROUPES) {
            return erreur("creer_groupe", "E18");
        }
        groupes.add(new Groupe(nom, u.getEmail()));
        return ok("creer_groupe", nom);
    }

    /** email,ajouter_membre,groupe,ami */
    private String ajouterMembre(Utilisateur u, String reste) {
        String[] p = reste.split(",", 2);
        if (p.length < 2) {
            return erreur("ajouter_membre", "E01");
        }
        String nom = p[0].trim().toLowerCase();
        String ami = p[1].trim().toLowerCase();
        Groupe g = chercherGroupe(nom);
        if (g == null) {
            return erreur("ajouter_membre", "E15");
        }
        if (!g.estAdmin(u.getEmail())) {
            return erreur("ajouter_membre", "E16");
        }
        Utilisateur cible = chercherUtilisateur(ami);
        if (cible == null) {
            return erreur("ajouter_membre", "E05");
        }
        if (!u.estAmi(ami)) {
            return erreur("ajouter_membre", "E13");
        }
        if (g.estMembre(ami)) {
            return erreur("ajouter_membre", "E19");
        }
        if (g.nombreMembres() >= MAX_MEMBRES) {
            return erreur("ajouter_membre", "E18");
        }
        g.ajouterMembre(ami);
        cible.deposer(new Message("GROUPE", u.getEmail(), "#" + nom,
                "Ajout au groupe", "Tu as ete ajoute au groupe " + nom), MAX_MESSAGES);
        return ok("ajouter_membre", nom, ami);
    }

    /** email,retirer_membre,groupe,membre */
    private String retirerMembre(Utilisateur u, String reste) {
        String[] p = reste.split(",", 2);
        if (p.length < 2) {
            return erreur("retirer_membre", "E01");
        }
        String nom = p[0].trim().toLowerCase();
        String membre = p[1].trim().toLowerCase();
        Groupe g = chercherGroupe(nom);
        if (g == null) {
            return erreur("retirer_membre", "E15");
        }
        if (!g.estAdmin(u.getEmail())) {
            return erreur("retirer_membre", "E16");
        }
        if (membre.equals(u.getEmail())) {
            return erreur("retirer_membre", "E20");
        }
        if (!g.estMembre(membre)) {
            return erreur("retirer_membre", "E17");
        }
        g.retirerMembre(membre);
        return ok("retirer_membre", nom, membre);
    }

    /** email,message_groupe,groupe,sujet,corps */
    private String messageGroupe(Utilisateur u, String reste) {
        String[] p = reste.split(",", 3);
        if (p.length < 3) {
            return erreur("message_groupe", "E01");
        }
        String nom = p[0].trim().toLowerCase();
        String sujet = nettoyer(p[1], MAX_SUJET);
        String corps = nettoyer(p[2], MAX_CORPS);
        if (sujet.isEmpty() || corps.isEmpty()) {
            return erreur("message_groupe", "E01");
        }
        Groupe g = chercherGroupe(nom);
        if (g == null) {
            return erreur("message_groupe", "E15");
        }
        if (!g.estMembre(u.getEmail())) {
            return erreur("message_groupe", "E17");
        }
        int nb = 0;
        for (String membre : g.getMembres()) {
            Utilisateur m = chercherUtilisateur(membre);
            if (m != null && !membre.equals(u.getEmail())) {
                m.deposer(new Message("MESSAGE", u.getEmail(), "#" + nom, sujet, corps), MAX_MESSAGES);
                nb++;
            }
        }
        return ok("message_groupe", String.valueOf(nb));
    }

    private String listeGroupes(Utilisateur u) {
        ArrayList<String> morceaux = new ArrayList<>();
        for (Groupe g : groupes) {
            if (g.estMembre(u.getEmail())) {
                morceaux.add(g.versProtocole());
            }
        }
        return ok("liste_groupes", String.join(";", morceaux));
    }

    // ======================= ÉCHANGES ANONYMES =======================

    /** email,anonyme_associer,empreinte (SHA-256 du code commun, 64 caractères hexa) */
    private String anonymeAssocier(Utilisateur u, String reste, long maintenant) {
        String empreinte = reste.trim().toLowerCase();
        if (!empreinte.matches("[0-9a-f]{64}")) {
            return erreur("anonyme_associer", "E01");
        }
        if (chercherAssociation(empreinte) != null) {
            return erreur("anonyme_associer", "E22");          // ce code est déjà pris
        }
        // On supprime les demandes trop anciennes (le "temps limité")
        for (int i = demandesAnonymes.size() - 1; i >= 0; i--) {
            if (demandesAnonymes.get(i).estExpiree(maintenant, delaiAssociationMs)) {
                demandesAnonymes.remove(i);
            }
        }
        DemandeAnonyme attente = null;
        for (DemandeAnonyme d : demandesAnonymes) {
            if (d.getEmpreinte().equals(empreinte)) {
                attente = d;
            }
        }
        if (attente != null && attente.getEmail().equals(u.getEmail())) {
            attente.renouveler(maintenant);                    // il renvoie sa propre demande
            return ok("anonyme_associer", "EN_ATTENTE");
        }
        if (nombreAssociations(u.getEmail()) >= MAX_ASSOCIATIONS) {
            return erreur("anonyme_associer", "E18");
        }
        if (attente == null) {
            demandesAnonymes.add(new DemandeAnonyme(empreinte, u.getEmail(), maintenant));
            return ok("anonyme_associer", "EN_ATTENTE");
        }
        // Quelqu'un d'autre attendait avec le même code : l'association est créée
        if (nombreAssociations(attente.getEmail()) >= MAX_ASSOCIATIONS) {
            return erreur("anonyme_associer", "E18");
        }
        demandesAnonymes.remove(attente);
        associations.add(new Association(empreinte, attente.getEmail(), u.getEmail()));
        Utilisateur premier = chercherUtilisateur(attente.getEmail());
        if (premier != null) {
            premier.deposer(new Message("ANONYME", "anonyme", premier.getEmail(),
                    "Association", "association anonyme etablie"), MAX_MESSAGES);
        }
        return ok("anonyme_associer", "ASSOCIE");
    }

    /** email,anonyme_message,empreinte,message_chiffre_hexa */
    private String anonymeMessage(Utilisateur u, String reste) {
        String[] p = reste.split(",", 2);
        if (p.length < 2) {
            return erreur("anonyme_message", "E01");
        }
        String empreinte = p[0].trim().toLowerCase();
        String chiffre = p[1].trim().toLowerCase();
        if (!chiffre.matches("[0-9a-f]{2,400}") || chiffre.length() % 2 != 0) {
            return erreur("anonyme_message", "E01");
        }
        Association a = chercherAssociation(empreinte);
        if (a == null || !a.concerne(u.getEmail())) {
            return erreur("anonyme_message", "E21");
        }
        String destinataire = a.autre(u.getEmail());
        a.deposerPour(destinataire, chiffre, MAX_MESSAGES);   // rien n'est gardé chez l'auteur
        Utilisateur d = chercherUtilisateur(destinataire);
        if (d != null) {
            d.deposer(new Message("ANONYME", "anonyme", destinataire,
                    "Message anonyme", "1 message anonyme en attente"), MAX_MESSAGES);
        }
        return ok("anonyme_message");
    }

    /** email,anonyme_lecture,empreinte : lecture unique */
    private String anonymeLecture(Utilisateur u, String reste) {
        String empreinte = reste.trim().toLowerCase();
        Association a = chercherAssociation(empreinte);
        if (a == null || !a.concerne(u.getEmail())) {
            return erreur("anonyme_lecture", "E21");
        }
        ArrayList<String> messages = a.prendrePour(u.getEmail());   // ils sont effacés ici
        StringBuilder sb = new StringBuilder(ok("anonyme_lecture", String.valueOf(messages.size())));
        for (String m : messages) {
            sb.append("\n").append(m);
        }
        return sb.toString();
    }

    // ======================= OUTILS =======================

    private Utilisateur chercherUtilisateur(String email) {
        for (Utilisateur u : utilisateurs) {
            if (u.getEmail().equals(email)) {
                return u;
            }
        }
        return null;
    }

    private Groupe chercherGroupe(String nom) {
        for (Groupe g : groupes) {
            if (g.getNom().equals(nom)) {
                return g;
            }
        }
        return null;
    }

    private Association chercherAssociation(String empreinte) {
        for (Association a : associations) {
            if (a.getEmpreinte().equals(empreinte)) {
                return a;
            }
        }
        return null;
    }

    private int nombreAssociations(String email) {
        int n = 0;
        for (Association a : associations) {
            if (a.concerne(email)) {
                n++;
            }
        }
        return n;
    }

    /** 5 à 50 caractères, sans caractère qui casserait le protocole (, ; : / espace). */
    private boolean emailValide(String email) {
        return email.length() >= 5 && email.length() <= 50 && email.matches("[a-z0-9._+-]+@[a-z0-9.-]+");
    }

    /** 4 à 30 caractères, sans virgule ni retour à la ligne. */
    private boolean motDePasseValide(String mdp) {
        return mdp.length() >= 4 && mdp.length() <= 30
                && !mdp.contains(",") && !mdp.contains("\n") && !mdp.contains("\r");
    }

    /** Retire les retours à la ligne et coupe si trop long. */
    private String nettoyer(String texte, int longueurMax) {
        String propre = texte.replace("\r", " ").replace("\n", " ").trim();
        if (propre.length() > longueurMax) {
            propre = propre.substring(0, longueurMax);
        }
        return propre;
    }

    private String ok(String commande, String... donnees) {
        StringBuilder sb = new StringBuilder("serveur," + commande + ",OK");
        for (String d : donnees) {
            sb.append(",").append(d);
        }
        return sb.toString();
    }

    private String erreur(String commande, String code) {
        return "serveur," + commande + ",ERR," + code + "," + libelle(code);
    }

    private String libelle(String code) {
        switch (code) {
            case "E01": return "requete mal formee ou valeur invalide";
            case "E02": return "commande inconnue";
            case "E03": return "email deja utilise";
            case "E04": return "serveur plein (4 utilisateurs max)";
            case "E05": return "utilisateur inconnu";
            case "E06": return "mot de passe incorrect";
            case "E07": return "non connecte";
            case "E08": return "session ouverte sur un autre client";
            case "E09": return "deja ami";
            case "E10": return "invitation deja en cours";
            case "E11": return "aucune invitation de cet utilisateur";
            case "E12": return "liste d'amis pleine (4 max)";
            case "E13": return "cet utilisateur n'est pas votre ami";
            case "E14": return "groupe deja existant";
            case "E15": return "groupe inconnu";
            case "E16": return "reserve a l'administrateur du groupe";
            case "E17": return "non membre du groupe";
            case "E18": return "limite atteinte";
            case "E19": return "deja membre du groupe";
            case "E20": return "action impossible sur soi-meme";
            case "E21": return "code commun inconnu";
            case "E22": return "code commun deja utilise";
            case "E23": return "compte deja connecte sur un autre client";
            case "E24": return "compte bloque temporairement (trop d'echecs)";
            case "E25": return "trop de requetes";
            case "E26": return "vous avez bloque cet utilisateur";
            default:    return "erreur";
        }
    }

    private void journal(String texte) {
        String heure = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        System.out.println("[" + heure + "] " + texte);
    }

    private void securite(String texte) {
        journal("[SECU] " + texte);
    }

    /** Coupe les lignes très longues dans le journal pour qu'il reste lisible. */
    private String abreger(String texte) {
        return texte.length() > 160 ? texte.substring(0, 160) + "..." : texte;
    }

    private void afficherEtat() {
        StringBuilder sb = new StringBuilder("           etat : ");
        for (Utilisateur u : utilisateurs) {
            sb.append(u.getEmail()).append("(")
              .append(u.estConnecte() ? u.getStatut() : "HORS_LIGNE")
              .append(",amis=").append(u.nombreAmis())
              .append(",msg=").append(u.nombreMessages()).append(") ");
        }
        sb.append(" groupes=").append(groupes.size()).append(" anonymes=").append(associations.size());
        System.out.println(sb);
    }
}
