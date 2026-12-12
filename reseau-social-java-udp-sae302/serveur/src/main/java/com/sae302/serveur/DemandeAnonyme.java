package com.sae302.serveur;

/**
 * Une demande d'association anonyme en attente : quelqu'un a saisi un code,
 * le serveur attend que quelqu'un d'autre saisisse le même dans le temps limite.
 */
public class DemandeAnonyme {

    private final String empreinte;
    private final String email;
    private long instant;                      // heure (ms) de la demande

    public DemandeAnonyme(String empreinte, String email, long instant) {
        this.empreinte = empreinte;
        this.email = email;
        this.instant = instant;
    }

    public String getEmpreinte() {
        return empreinte;
    }

    public String getEmail() {
        return email;
    }

    public void renouveler(long maintenant) {
        instant = maintenant;
    }

    public boolean estExpiree(long maintenant, long delai) {
        return maintenant - instant > delai;
    }
}
