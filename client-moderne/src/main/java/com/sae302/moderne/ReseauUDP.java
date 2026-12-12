package com.sae302.moderne;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

/**
 * La partie réseau du client : envoyer une requête au serveur et attendre SA réponse,
 * sans jamais rester bloqué plus de 1,5 s.
 */
public class ReseauUDP {

    public static final int PORT_SERVEUR = 3333;
    private static final int DELAI_MAX_MS = 1500;

    private final DatagramSocket socket;
    private final InetAddress serveur;

    public ReseauUDP(String hote) throws IOException {
        serveur = InetAddress.getByName(hote);
        socket = new DatagramSocket();          // port local choisi par le système
        socket.setSoTimeout(DELAI_MAX_MS);
    }

    /** Envoie "login,commande,..." et renvoie la réponse, ou null si le serveur ne répond pas. */
    public String requete(String texte) throws IOException {
        byte[] octets = texte.getBytes(StandardCharsets.UTF_8);
        socket.send(new DatagramPacket(octets, octets.length, serveur, PORT_SERVEUR));

        // La réponse attendue commence par "serveur,<même commande>," (ou "serveur,?," en cas de flood)
        String commande = texte.split(",", 3)[1];
        String debutAttendu = "serveur," + commande + ",";

        // Tampon de 65535 octets : la taille maximale d'un datagramme UDP
        byte[] tampon = new byte[65535];
        while (true) {
            DatagramPacket recu = new DatagramPacket(tampon, tampon.length);
            try {
                socket.receive(recu);
            } catch (SocketTimeoutException e) {
                return null;
            }
            String reponse = new String(recu.getData(), 0, recu.getLength(), StandardCharsets.UTF_8);
            if (reponse.startsWith(debutAttendu) || reponse.startsWith("serveur,?,")) {
                return reponse;
            }
            // sinon : vieille réponse arrivée en retard, on l'ignore et on attend la bonne
        }
    }

    public void fermer() {
        socket.close();
    }
}
