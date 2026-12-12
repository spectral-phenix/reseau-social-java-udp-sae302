package com.sae302.client;

import javax.swing.SwingUtilities;

/**
 * Point d'entrée du client graphique. Swing crée l'interface dans son propre fil
 * d'affichage (invokeLater) : on ne crée aucun thread nous-mêmes.
 */
public class ClientGraphique {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Controleur().afficher());
    }
}
