package com.sae302.moderne;

import javax.swing.SwingUtilities;

/**
 * SAÉ302 - Client graphique « moderne » (thème sombre, clic droit, notifications).
 * Même serveur, même protocole et mêmes règles que le client d'origine.
 */
public class ClientModerne {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Theme.installer();
            new Controleur().afficher();
        });
    }
}
