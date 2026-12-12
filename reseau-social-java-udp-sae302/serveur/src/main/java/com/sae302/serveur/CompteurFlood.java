package com.sae302.serveur;

/**
 * Compte les requêtes d'un client (IP + port) pour détecter un flood :
 * plus de "max" requêtes dans la même seconde => client ignoré quelques secondes.
 */
public class CompteurFlood {

    private long debutFenetre;                 // début de la seconde en cours (ms)
    private int nombre;                        // requêtes reçues dans cette seconde
    private long bloqueJusqua;                 // fin de la pénalité (ms)

    /**
     * Enregistre une requête. Renvoie 0 si elle est acceptée, 1 si le client est
     * (encore) pénalisé, 2 si cette requête vient de déclencher la pénalité.
     */
    public int enregistrer(long maintenant, int max, long penalite) {
        if (maintenant < bloqueJusqua) {
            return 1;
        }
        if (maintenant - debutFenetre >= 1000) {
            debutFenetre = maintenant;         // nouvelle seconde : on repart de zéro
            nombre = 0;
        }
        nombre++;
        if (nombre > max) {
            bloqueJusqua = maintenant + penalite;
            return 2;
        }
        return 0;
    }
}
