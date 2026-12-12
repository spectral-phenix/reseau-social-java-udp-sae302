package com.sae302.scenario;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * SAÉ302 (2026) - Client scénario : vérifie automatiquement chaque commande du serveur,
 * dans le cas normal et dans les cas d'erreur.
 *
 * IMPORTANT : lancer le serveur en MODE TEST (argument "test"), avec un serveur vide.
 * Les délais y sont raccourcis : expiration de session 6 s, association anonyme 3 s,
 * blocage anti-force brute 3 s, pénalité anti-flood 2 s.
 */
public class ClientScenario {

    static final int PORT_SERVEUR = 3333;
    static final int DELAI_MAX_MS = 2000;
    static final int PAUSE_MS = 60;            // ~16 requêtes/s max : on ne déclenche pas l'anti-flood

    private final InetAddress serveur;
    private int reussis = 0;
    private int rates = 0;

    public ClientScenario(String hote) throws IOException {
        serveur = InetAddress.getByName(hote);
    }

    public static void main(String[] args) throws Exception {
        String hote = (args.length > 0) ? args[0] : "127.0.0.1";
        ClientScenario c = new ClientScenario(hote);
        c.jouerScenario();
        c.bilan();
    }

    // ======================= OUTILS D'ENVOI ET DE VÉRIFICATION =======================

    private DatagramSocket nouveauClient() throws IOException {
        DatagramSocket s = new DatagramSocket();
        s.setSoTimeout(DELAI_MAX_MS);
        return s;
    }

    private String envoyerOctets(DatagramSocket s, byte[] octets) throws IOException {
        s.send(new DatagramPacket(octets, octets.length, serveur, PORT_SERVEUR));
        byte[] tampon = new byte[65535];
        DatagramPacket recu = new DatagramPacket(tampon, tampon.length);
        try {
            s.receive(recu);
        } catch (SocketTimeoutException e) {
            return null;
        }
        return new String(recu.getData(), 0, recu.getLength(), StandardCharsets.UTF_8);
    }

    private String requete(DatagramSocket s, String texte) throws Exception {
        Thread.sleep(PAUSE_MS);
        return envoyerOctets(s, texte.getBytes(StandardCharsets.UTF_8));
    }

    private void resultat(boolean ok, String requete, String attendu, String recu) {
        if (ok) {
            reussis++;
        } else {
            rates++;
        }
        String req = requete.length() > 90 ? requete.substring(0, 90) + "..." : requete;
        System.out.println((ok ? "[OK]    " : "[ECHEC] ") + req.replace("\n", "\\n"));
        System.out.println("        attendu : " + attendu.replace("\n", "\\n"));
        System.out.println("        recu    : " + (recu == null ? "(rien, delai depasse)" : recu.replace("\n", "\\n")));
    }

    /** La réponse doit COMMENCER par "attendu". */
    private String verifier(DatagramSocket s, String texte, String attendu) throws Exception {
        String r = requete(s, texte);
        resultat(r != null && r.startsWith(attendu), texte, attendu, r);
        return r;
    }

    /** La réponse doit être EXACTEMENT "attendu". */
    private String verifierExact(DatagramSocket s, String texte, String attendu) throws Exception {
        String r = requete(s, texte);
        resultat(attendu.equals(r), texte, "(exactement) " + attendu, r);
        return r;
    }

    /** La réponse doit commencer par "debut" ET contenir "fragment". */
    private String verifierContient(DatagramSocket s, String texte, String debut, String fragment) throws Exception {
        String r = requete(s, texte);
        resultat(r != null && r.startsWith(debut) && r.contains(fragment), texte, debut + " ... " + fragment, r);
        return r;
    }

    private void controle(boolean ok, String description) {
        resultat(ok, description, "vrai", ok ? "vrai" : "faux");
    }

    private void titre(String t) {
        System.out.println();
        System.out.println("=== " + t + " ===");
    }

    private void attendre(long ms, String pourquoi) throws InterruptedException {
        System.out.println("        ... attente " + ms / 1000.0 + " s (" + pourquoi + ")");
        Thread.sleep(ms);
    }

    // ======================= OUTILS DE CHIFFREMENT (comme le futur client) =======================

    static byte[] xor(byte[] donnees, byte[] cle) {
        byte[] r = new byte[donnees.length];
        for (int i = 0; i < donnees.length; i++) {
            r[i] = (byte) (donnees[i] ^ cle[i % cle.length]);
        }
        return r;
    }

    static String versHex(byte[] octets) {
        StringBuilder sb = new StringBuilder();
        for (byte b : octets) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    static byte[] depuisHex(String hex) {
        byte[] o = new byte[hex.length() / 2];
        for (int i = 0; i < o.length; i++) {
            o[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
        }
        return o;
    }

    static String empreinte(String code) throws NoSuchAlgorithmException {
        return versHex(MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8)));
    }

    // ======================= LE SCÉNARIO =======================

    private void jouerScenario() throws Exception {
        DatagramSocket alice = nouveauClient();
        DatagramSocket bob = nouveauClient();
        DatagramSocket carol = nouveauClient();
        DatagramSocket dave = nouveauClient();
        DatagramSocket intrus = nouveauClient();
        DatagramSocket bob2 = nouveauClient();   // le 2e PC de Bob

        titre("1. AIDE ET INSCRIPTION");
        verifier(intrus, "x,aide", "serveur,aide,OK,aide;inscription;connexion");
        verifierExact(alice, "alice@mail.fr,inscription,mdpA", "serveur,inscription,OK");
        verifierExact(bob, "bob@mail.fr,inscription,mdpB", "serveur,inscription,OK");
        verifierExact(carol, "carol@mail.fr,inscription,mdpC", "serveur,inscription,OK");
        verifierExact(dave, "dave@mail.fr,inscription,mdpD", "serveur,inscription,OK");
        verifier(alice, "alice@mail.fr,inscription,mdpA", "serveur,inscription,ERR,E03");
        verifier(intrus, "eve@mail.fr,inscription,mdpE", "serveur,inscription,ERR,E04");
        verifier(intrus, "pas-un-email,inscription,mdpX", "serveur,inscription,ERR,E01");
        verifier(intrus, "x@y.fr,inscription,abc", "serveur,inscription,ERR,E01");
        verifier(intrus, "x@y.fr,inscription,ab,cd", "serveur,inscription,ERR,E01");

        titre("2. CONNEXION ET REQUETES INVALIDES");
        verifier(alice, "alice@mail.fr,liste_amis", "serveur,liste_amis,ERR,E07");
        verifier(alice, "alice@mail.fr,connexion,mauvais", "serveur,connexion,ERR,E06");
        verifier(intrus, "inconnu@mail.fr,connexion,xxxx", "serveur,connexion,ERR,E05");
        verifierExact(alice, "ALICE@Mail.fr,connexion,mdpA", "serveur,connexion,OK");
        verifierExact(bob, "bob@mail.fr,connexion,mdpB", "serveur,connexion,OK");
        verifierExact(carol, "carol@mail.fr,connexion,mdpC", "serveur,connexion,OK");
        verifier(alice, "alice@mail.fr,commande_bidon", "serveur,commande_bidon,ERR,E02");
        verifier(alice, "alice@mail.fr,lecture\nserveur,faux", "serveur,?,ERR,E02");
        verifier(intrus, "bonjour", "serveur,?,ERR,E01");
        verifier(intrus, "alice@mail.fr,lecture", "serveur,lecture,ERR,E08");

        titre("3. AMIS");
        verifierExact(alice, "alice@mail.fr,demande_ami,bob@mail.fr", "serveur,demande_ami,OK,bob@mail.fr");
        verifier(alice, "alice@mail.fr,demande_ami,bob@mail.fr", "serveur,demande_ami,ERR,E10");
        verifier(alice, "alice@mail.fr,demande_ami,alice@mail.fr", "serveur,demande_ami,ERR,E20");
        verifier(alice, "alice@mail.fr,demande_ami,zorro@mail.fr", "serveur,demande_ami,ERR,E05");
        verifierExact(alice, "alice@mail.fr,demande_ami,carol@mail.fr", "serveur,demande_ami,OK,carol@mail.fr");
        verifierExact(bob, "bob@mail.fr,invitations", "serveur,invitations,OK,alice@mail.fr");
        verifier(bob, "bob@mail.fr,lecture", "serveur,lecture,OK,1\nINVITATION,alice@mail.fr,bob@mail.fr,Demande d'ami");
        verifierExact(bob, "bob@mail.fr,accepter_ami,alice@mail.fr", "serveur,accepter_ami,OK,alice@mail.fr");
        verifier(bob, "bob@mail.fr,accepter_ami,alice@mail.fr", "serveur,accepter_ami,ERR,E11");
        verifierExact(carol, "carol@mail.fr,accepter_ami,alice@mail.fr", "serveur,accepter_ami,OK,alice@mail.fr");
        verifier(alice, "alice@mail.fr,lecture", "serveur,lecture,OK,2\nACCEPTATION,bob@mail.fr,alice@mail.fr,Invitation acceptee");
        verifier(alice, "alice@mail.fr,demande_ami,bob@mail.fr", "serveur,demande_ami,ERR,E09");
        verifierExact(bob, "bob@mail.fr,demande_ami,carol@mail.fr", "serveur,demande_ami,OK,carol@mail.fr");
        verifierExact(carol, "carol@mail.fr,accepter_ami,bob@mail.fr", "serveur,accepter_ami,OK,bob@mail.fr");
        verifierExact(alice, "alice@mail.fr,liste_amis", "serveur,liste_amis,OK,bob@mail.fr:EN_LIGNE;carol@mail.fr:EN_LIGNE");

        titre("4. MESSAGES PRIVES, ACCENTS, TOUS");
        verifierExact(alice, "alice@mail.fr,message,bob@mail.fr,Salut,Ça va, été à Montbéliard ?", "serveur,message,OK,1");
        verifierContient(bob, "bob@mail.fr,lecture", "serveur,lecture,OK,2",
                "MESSAGE,alice@mail.fr,bob@mail.fr,Salut,Ça va, été à Montbéliard ?");
        verifierExact(bob, "bob@mail.fr,lecture", "serveur,lecture,OK,0");
        verifier(alice, "alice@mail.fr,message,dave@mail.fr,Coucou,test", "serveur,message,ERR,E13");
        verifier(alice, "alice@mail.fr,message,bob@mail.fr,incomplet", "serveur,message,ERR,E01");
        verifier(alice, "alice@mail.fr,message,bob@mail.fr, ,corps", "serveur,message,ERR,E01");
        verifierExact(alice, "alice@mail.fr,message,TOUS,Annonce,Bonjour a tous", "serveur,message,OK,2");
        verifierContient(carol, "carol@mail.fr,lecture", "serveur,lecture,OK,", "MESSAGE,alice@mail.fr,TOUS,Annonce,Bonjour a tous");

        titre("5. LIMITE DES 10 DERNIERS MESSAGES");
        verifierExact(bob, "bob@mail.fr,deconnexion", "serveur,deconnexion,OK");
        for (int i = 1; i <= 12; i++) {
            verifier(alice, "alice@mail.fr,message,bob@mail.fr,Message " + i + ",corps " + i, "serveur,message,OK");
        }
        verifierExact(bob, "bob@mail.fr,connexion,mdpB", "serveur,connexion,OK");
        verifier(bob, "bob@mail.fr,lecture", "serveur,lecture,OK,10\nMESSAGE,alice@mail.fr,bob@mail.fr,Message 3,corps 3");

        titre("6. STATUT");
        verifierExact(bob, "bob@mail.fr,statut,ABSENT", "serveur,statut,OK,ABSENT");
        verifier(bob, "bob@mail.fr,statut,ENDORMI", "serveur,statut,ERR,E01");
        verifier(bob, "bob@mail.fr,statut,HORS_LIGNE", "serveur,statut,ERR,E01");
        verifierExact(alice, "alice@mail.fr,liste_amis", "serveur,liste_amis,OK,bob@mail.fr:ABSENT;carol@mail.fr:EN_LIGNE");

        titre("7. ACCUSE DE LECTURE (VU)");
        verifierExact(bob, "bob@mail.fr,vu,alice@mail.fr", "serveur,vu,OK");
        verifierExact(alice, "alice@mail.fr,lecture", "serveur,lecture,OK,1\nVU,bob@mail.fr,alice@mail.fr,Lu,messages lus");
        verifier(bob, "bob@mail.fr,vu,dave@mail.fr", "serveur,vu,ERR,E13");

        titre("8. AMIS EN COMMUN");
        verifierExact(alice, "alice@mail.fr,amis_communs,bob@mail.fr", "serveur,amis_communs,OK,carol@mail.fr");
        verifier(alice, "alice@mail.fr,amis_communs,dave@mail.fr", "serveur,amis_communs,ERR,E13");

        titre("9. GROUPES");
        verifierExact(alice, "alice@mail.fr,creer_groupe,projet", "serveur,creer_groupe,OK,projet");
        verifier(bob, "bob@mail.fr,creer_groupe,projet", "serveur,creer_groupe,ERR,E14");
        verifier(alice, "alice@mail.fr,creer_groupe,nom invalide!", "serveur,creer_groupe,ERR,E01");
        verifierExact(alice, "alice@mail.fr,ajouter_membre,projet,bob@mail.fr", "serveur,ajouter_membre,OK,projet,bob@mail.fr");
        verifier(alice, "alice@mail.fr,ajouter_membre,projet,bob@mail.fr", "serveur,ajouter_membre,ERR,E19");
        verifier(alice, "alice@mail.fr,ajouter_membre,projet,dave@mail.fr", "serveur,ajouter_membre,ERR,E13");
        verifier(bob, "bob@mail.fr,ajouter_membre,projet,carol@mail.fr", "serveur,ajouter_membre,ERR,E16");
        verifier(alice, "alice@mail.fr,ajouter_membre,inconnu,bob@mail.fr", "serveur,ajouter_membre,ERR,E15");
        verifierExact(alice, "alice@mail.fr,ajouter_membre,projet,carol@mail.fr", "serveur,ajouter_membre,OK,projet,carol@mail.fr");
        verifier(bob, "bob@mail.fr,lecture", "serveur,lecture,OK,1\nGROUPE,alice@mail.fr,#projet");
        verifierExact(bob, "bob@mail.fr,liste_groupes",
                "serveur,liste_groupes,OK,projet:alice@mail.fr:alice@mail.fr/bob@mail.fr/carol@mail.fr");
        verifierExact(bob, "bob@mail.fr,message_groupe,projet,Reunion,RDV a 14h", "serveur,message_groupe,OK,2");
        verifierExact(dave, "dave@mail.fr,connexion,mdpD", "serveur,connexion,OK");
        verifier(dave, "dave@mail.fr,message_groupe,projet,Intrus,coucou", "serveur,message_groupe,ERR,E17");
        verifierExact(alice, "alice@mail.fr,retirer_membre,projet,carol@mail.fr", "serveur,retirer_membre,OK,projet,carol@mail.fr");
        verifier(alice, "alice@mail.fr,retirer_membre,projet,carol@mail.fr", "serveur,retirer_membre,ERR,E17");
        verifier(alice, "alice@mail.fr,retirer_membre,projet,alice@mail.fr", "serveur,retirer_membre,ERR,E20");

        titre("10. BLOCAGE DISCRET");
        verifierExact(dave, "dave@mail.fr,demande_ami,carol@mail.fr", "serveur,demande_ami,OK,carol@mail.fr");
        verifierExact(carol, "carol@mail.fr,bloquer,dave@mail.fr", "serveur,bloquer,OK,dave@mail.fr");
        verifierExact(carol, "carol@mail.fr,invitations", "serveur,invitations,OK,");
        verifierExact(dave, "dave@mail.fr,demande_ami,carol@mail.fr", "serveur,demande_ami,OK,carol@mail.fr");
        verifierExact(carol, "carol@mail.fr,invitations", "serveur,invitations,OK,");
        verifier(dave, "dave@mail.fr,message,carol@mail.fr,Coucou,test", "serveur,message,ERR,E13");
        verifier(carol, "carol@mail.fr,demande_ami,dave@mail.fr", "serveur,demande_ami,ERR,E26");
        verifier(carol, "carol@mail.fr,bloquer,carol@mail.fr", "serveur,bloquer,ERR,E20");
        verifierExact(carol, "carol@mail.fr,debloquer,dave@mail.fr", "serveur,debloquer,OK,dave@mail.fr");

        titre("11. ECHANGES ANONYMES CHIFFRES");
        String emp = empreinte("Tigre42");
        String clair = "RDV demain 14h, salle 107";
        String chiffre = versHex(xor(clair.getBytes(StandardCharsets.UTF_8), "Tigre42".getBytes(StandardCharsets.UTF_8)));
        verifierExact(alice, "alice@mail.fr,anonyme_associer," + emp, "serveur,anonyme_associer,OK,EN_ATTENTE");
        verifierExact(alice, "alice@mail.fr,anonyme_associer," + emp, "serveur,anonyme_associer,OK,EN_ATTENTE");
        verifierExact(bob, "bob@mail.fr,anonyme_associer," + emp, "serveur,anonyme_associer,OK,ASSOCIE");
        verifierContient(alice, "alice@mail.fr,lecture", "serveur,lecture,OK,", "ANONYME,anonyme,alice@mail.fr,Association");
        verifierExact(alice, "alice@mail.fr,anonyme_message," + emp + "," + chiffre, "serveur,anonyme_message,OK");
        verifierContient(bob, "bob@mail.fr,lecture", "serveur,lecture,OK,", "ANONYME,anonyme,bob@mail.fr,Message anonyme");
        String r = verifierExact(bob, "bob@mail.fr,anonyme_lecture," + emp, "serveur,anonyme_lecture,OK,1\n" + chiffre);
        if (r != null && r.contains("\n")) {
            String recuHex = r.split("\n")[1];
            String dechiffre = new String(xor(depuisHex(recuHex), "Tigre42".getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8);
            controle(dechiffre.equals(clair), "Bob dechiffre le message : \"" + dechiffre + "\"");
        }
        verifierExact(bob, "bob@mail.fr,anonyme_lecture," + emp, "serveur,anonyme_lecture,OK,0");
        verifierExact(alice, "alice@mail.fr,anonyme_lecture," + emp, "serveur,anonyme_lecture,OK,0");
        verifier(bob, "bob@mail.fr,anonyme_lecture," + empreinte("Lion99"), "serveur,anonyme_lecture,ERR,E21");
        verifier(carol, "carol@mail.fr,anonyme_associer," + emp, "serveur,anonyme_associer,ERR,E22");
        verifier(alice, "alice@mail.fr,anonyme_message," + emp + ",zz", "serveur,anonyme_message,ERR,E01");
        verifier(alice, "alice@mail.fr,anonyme_message," + emp + ",abc", "serveur,anonyme_message,ERR,E01");
        verifier(alice, "alice@mail.fr,anonyme_associer,pas-une-empreinte", "serveur,anonyme_associer,ERR,E01");
        String emp2 = empreinte("Chat7");
        verifierExact(carol, "carol@mail.fr,anonyme_associer," + emp2, "serveur,anonyme_associer,OK,EN_ATTENTE");
        attendre(3500, "la demande de Carol expire (3 s en mode test)");
        verifierExact(dave, "dave@mail.fr,anonyme_associer," + emp2, "serveur,anonyme_associer,OK,EN_ATTENTE");

        titre("12. CHANGEMENT DE MOT DE PASSE");
        verifier(dave, "dave@mail.fr,changer_mdp,faux,nouveauD", "serveur,changer_mdp,ERR,E06");
        verifier(dave, "dave@mail.fr,changer_mdp,mdpD,ab", "serveur,changer_mdp,ERR,E01");
        verifier(dave, "dave@mail.fr,changer_mdp,mdpD,avec,virgule", "serveur,changer_mdp,ERR,E01");
        verifierExact(dave, "dave@mail.fr,changer_mdp,mdpD,nouveauD", "serveur,changer_mdp,OK");
        verifierExact(dave, "dave@mail.fr,deconnexion", "serveur,deconnexion,OK");
        verifier(dave, "dave@mail.fr,connexion,mdpD", "serveur,connexion,ERR,E06");
        verifierExact(dave, "dave@mail.fr,connexion,nouveauD", "serveur,connexion,OK");
        verifierExact(dave, "dave@mail.fr,deconnexion", "serveur,deconnexion,OK");

        titre("13. ANTI-FORCE BRUTE (5 essais, blocage 3 s en mode test)");
        for (int i = 1; i <= 5; i++) {
            verifier(intrus, "dave@mail.fr,connexion,essai" + i, "serveur,connexion,ERR,E06");
        }
        verifier(intrus, "dave@mail.fr,connexion,nouveauD", "serveur,connexion,ERR,E24");
        verifier(bob, "bob@mail.fr,lecture", "serveur,lecture,OK");          // garde la session de Bob active
        attendre(3500, "fin du blocage du compte de Dave");
        verifierExact(intrus, "dave@mail.fr,connexion,nouveauD", "serveur,connexion,OK");

        titre("14. DOUBLE CONNEXION ET EXPIRATION DE SESSION");
        verifier(bob2, "bob@mail.fr,connexion,mdpB", "serveur,connexion,ERR,E23");
        verifierExact(bob, "bob@mail.fr,connexion,mdpB", "serveur,connexion,OK");   // même client : accepté
        attendre(6500, "la session de Bob expire (6 s sans requete en mode test)");
        verifierExact(bob2, "bob@mail.fr,connexion,mdpB", "serveur,connexion,OK");
        verifier(bob, "bob@mail.fr,lecture", "serveur,lecture,ERR,E08");
        verifierExact(alice, "alice@mail.fr,liste_amis", "serveur,liste_amis,ERR,E07,non connecte");

        titre("15. ANTI-FLOOD (plus de 20 requetes par seconde)");
        DatagramSocket flood = nouveauClient();
        int nbE25 = 0;
        for (int i = 0; i < 30; i++) {
            String rep = envoyerOctets(flood, "x,aide".getBytes(StandardCharsets.UTF_8));
            if (rep != null && rep.startsWith("serveur,?,ERR,E25")) {
                nbE25++;
            }
        }
        controle(nbE25 >= 9, "30 requetes envoyees d'un coup : " + nbE25 + " refusees avec E25");
        attendre(2500, "fin de la penalite anti-flood");
        verifier(flood, "x,aide", "serveur,aide,OK");

        titre("16. SUPPRESSION DE COMPTE ET TRANSFERT D'ADMINISTRATION");
        verifierExact(alice, "alice@mail.fr,connexion,mdpA", "serveur,connexion,OK");
        verifier(alice, "alice@mail.fr,suppression,mauvais", "serveur,suppression,ERR,E06");
        verifierExact(alice, "alice@mail.fr,suppression,mdpA", "serveur,suppression,OK");
        verifierExact(bob2, "bob@mail.fr,liste_groupes", "serveur,liste_groupes,OK,projet:bob@mail.fr:bob@mail.fr");
        verifierExact(bob2, "bob@mail.fr,liste_amis", "serveur,liste_amis,OK,carol@mail.fr:HORS_LIGNE");
        verifier(bob2, "bob@mail.fr,anonyme_lecture," + emp, "serveur,anonyme_lecture,ERR,E21");
        verifier(alice, "alice@mail.fr,connexion,mdpA", "serveur,connexion,ERR,E05");

        titre("17. ROBUSTESSE");
        StringBuilder enorme = new StringBuilder("bob@mail.fr,message,carol@mail.fr,Gros,");
        for (int i = 0; i < 5000; i++) {
            enorme.append('a');
        }
        verifier(intrus, enorme.toString(), "serveur,?,ERR,E01");
        Thread.sleep(PAUSE_MS);
        String rAleatoire = envoyerOctets(intrus, new byte[]{(byte) 0xff, (byte) 0xfe, 0x00, 0x01, 0x7f});
        resultat(rAleatoire != null && rAleatoire.startsWith("serveur,?,ERR,E01"), "(octets aleatoires)", "serveur,?,ERR,E01", rAleatoire);
        verifier(bob2, "bob@mail.fr,message,carol@mail.fr,Long," + "b".repeat(300), "serveur,message,OK,1");
        verifier(bob2, "bob@mail.fr,lecture", "serveur,lecture,OK");   // le serveur tourne toujours

        titre("18. DECONNEXION");
        verifierExact(bob2, "bob@mail.fr,deconnexion", "serveur,deconnexion,OK");
        verifier(bob2, "bob@mail.fr,lecture", "serveur,lecture,ERR,E07");

        for (DatagramSocket s : new DatagramSocket[]{alice, bob, carol, dave, intrus, bob2, flood}) {
            s.close();
        }
    }

    private void bilan() {
        System.out.println();
        System.out.println("=========================================");
        System.out.println(" BILAN : " + reussis + " tests reussis, " + rates + " echoues");
        System.out.println("=========================================");
    }
}
