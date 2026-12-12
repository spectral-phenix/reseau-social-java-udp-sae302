package com.sae302.moderne;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Outils des échanges anonymes, tous exécutés CÔTÉ CLIENT :
 * le code commun ne quitte jamais ce programme.
 */
public class Chiffrement {

    /** Empreinte SHA-256 du code, en hexadécimal : c'est elle qu'on envoie au serveur. */
    public static String empreinte(String code) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            return versHex(sha.digest(code.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);   // n'arrive jamais en Java standard
        }
    }

    /** Chiffre un texte par XOR avec le code et le renvoie en hexadécimal. */
    public static String chiffrer(String texte, String code) {
        return versHex(xor(texte.getBytes(StandardCharsets.UTF_8), code.getBytes(StandardCharsets.UTF_8)));
    }

    /** Déchiffre un message hexadécimal avec le code (le même XOR). */
    public static String dechiffrer(String hex, String code) {
        return new String(xor(depuisHex(hex), code.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8);
    }

    /** XOR octet par octet : le même appel chiffre et déchiffre. */
    static byte[] xor(byte[] donnees, byte[] cle) {
        byte[] resultat = new byte[donnees.length];
        for (int i = 0; i < donnees.length; i++) {
            resultat[i] = (byte) (donnees[i] ^ cle[i % cle.length]);
        }
        return resultat;
    }

    static String versHex(byte[] octets) {
        StringBuilder sb = new StringBuilder();
        for (byte b : octets) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    static byte[] depuisHex(String hex) {
        byte[] octets = new byte[hex.length() / 2];
        for (int i = 0; i < octets.length; i++) {
            octets[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
        }
        return octets;
    }
}
