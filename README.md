# NetSocial : réseau social client/serveur en Java et UDP (SAÉ 302)

> Un serveur UDP qui gère comptes, amitiés, messages, groupes et échanges anonymes chiffrés,
> un client de bureau façon messagerie moderne (Swing, MVC) et un client de test automatique
> qui valide le protocole en **146 tests**.

![Java](https://img.shields.io/badge/Java-11-ED8B00?logo=openjdk&logoColor=white)
![Swing](https://img.shields.io/badge/UI-Swing-5382A1)
![UDP](https://img.shields.io/badge/réseau-UDP%203333-0A7BBB)
![Maven](https://img.shields.io/badge/build-Maven-C71A36?logo=apachemaven&logoColor=white)
![Tests](https://img.shields.io/badge/tests-146%2F146-2ea44f)
![Sans thread](https://img.shields.io/badge/threads-0-lightgrey)

**Contexte :** projet de 2ᵉ année de BUT Réseaux & Télécommunications (IUT Nord Franche-Comté, décembre 2026),
réalisé en équipe de trois en **une semaine** dans le cadre de la SAÉ 302 *« Développer des applications communicantes »*.
Une SAÉ est un projet en situation professionnelle : à partir d'un sujet imposé, l'équipe conçoit le protocole,
développe, teste et présente une application qui fonctionne. J'y ai assuré le développement
(serveur, clients graphiques et client de test).

*English summary at the [end of this page](#english-summary).*

---

## Sommaire

- [Aperçu](#aperçu)
- [Fonctionnalités](#fonctionnalités)
- [Contraintes du sujet](#contraintes-du-sujet)
- [Architecture](#architecture)
- [Protocole](#protocole)
- [Échanges anonymes chiffrés](#échanges-anonymes-chiffrés)
- [Sécurité et robustesse](#sécurité-et-robustesse)
- [Le client moderne et le MVC](#le-client-moderne-et-le-mvc)
- [Installation et lancement](#installation-et-lancement)
- [Tests](#tests)
- [Structure du dépôt](#structure-du-dépôt)
- [Limites et pistes d'amélioration](#limites-et-pistes-damélioration)
- [English summary](#english-summary)

---

## Aperçu

| ![Conversation](docs/captures/02-conversation.png) | ![Clic droit sur un ami](docs/captures/03-clic-droit-ami.png) |
|:---:|:---:|
| *Conversation avec accusé de lecture « Vu », pastilles de non-lus et notifications* | *Clic droit sur un ami : écrire, amis en commun, groupe, retirer, bloquer* |
| ![Groupe](docs/captures/04-groupe.png) | ![Clic droit sur un groupe](docs/captures/05-clic-droit-groupe.png) |
| *Groupe de discussion, membres et administratrice à droite* | *Gestion des membres, réservée à l'administrateur* |
| ![Invitations](docs/captures/06-invitations.png) | ![Statut](docs/captures/07-statut.png) |
| *Invitations reçues : accepter ou refuser d'un clic* | *Changement de statut : en ligne, absent, ne pas déranger* |

<p align="center">
  <img src="docs/captures/01-connexion.png" width="420" alt="Écran de connexion"><br>
  <em>Écran de connexion : email, mot de passe et adresse du serveur</em>
</p>

🎬 **Vidéo de démonstration** (4 min, trois utilisateurs) : [docs/demo-client-moderne.mp4](docs/demo-client-moderne.mp4)

> Les comptes des captures (alice, bob, carol) sont fictifs.

---

## Fonctionnalités

**Comptes**
- Inscription, connexion, déconnexion, changement de mot de passe, suppression du compte (et de toutes ses traces).
- Statut visible par les amis : en ligne, absent, ne pas déranger (hors ligne automatiquement).

**Amis**
- Demandes d'ami (4 amis maximum), acceptation ou refus, suppression des deux côtés.
- Amis en commun, visibles seulement entre amis.
- **Blocage discret** : la personne bloquée n'est jamais prévenue, ses messages et invitations sont simplement ignorés.

**Messages**
- Messages privés, message à tous ses amis d'un coup, messages de groupe.
- Boîte aux lettres de 10 messages par utilisateur : un utilisateur absent retrouve ses messages à son retour.
- **Accusé de lecture** « Vu » quand l'ami a ouvert la conversation.

**Groupes**
- Création (le créateur devient administrateur), ajout et retrait de membres parmi ses amis.
- Si l'administrateur supprime son compte, le rôle passe automatiquement à un autre membre.

**Échanges anonymes chiffrés** (nouveauté du sujet 2026)
- Deux utilisateurs qui partagent un code secret s'écrivent sans être amis et sans que le destinataire sache qui écrit.
- Le serveur ne voit jamais le code ni le message en clair, et chaque message est effacé dès qu'il est lu.

**Client moderne**
- Interface sombre en trois colonnes, clic droit sur les amis et les groupes, notifications, pastilles de non-lus,
  avatars avec statut, boîtes de dialogue et confirmations avant les actions dangereuses.

---

## Contraintes du sujet

| Contrainte | Choix |
|---|---|
| Transport | **UDP**, port **3333** |
| Stockage | Tout en **RAM**, aucune base de données |
| Concurrence | **Aucun thread** : le serveur traite les datagrammes un par un, le client lit avec un `javax.swing.Timer` |
| Limites | 4 utilisateurs, 4 amis, 10 messages par boîte |
| Lecture | Le client vient chercher ses messages **toutes les 10 secondes** |
| Langage | Java 11, Swing, Maven (projets NetBeans) |

---

## Architecture

```mermaid
flowchart LR
    subgraph Clients
        CM["Client moderne<br/>(Swing, MVC)"]
        CG["Client graphique v2<br/>(Swing, MVC)"]
        CT["Client de test<br/>(146 tests)"]
    end
    subgraph Serveur["ServeurSocial (UDP 3333)"]
        B["Boucle de réception<br/>1 datagramme = 1 réponse"]
        S["Anti-flood, sessions,<br/>aiguillage des 27 commandes"]
        D[("Données en RAM<br/>utilisateurs, amis, boîtes,<br/>groupes, associations")]
        B --> S --> D
    end
    CM & CG & CT <-->|"requêtes et réponses texte"| B
```

**Traitement d'une requête par le serveur** (`ServeurSocial.traiter`) :

1. **Anti-flood** : un compteur par couple IP + port ; au-delà de 20 requêtes par seconde, le client est ignoré 5 s.
2. **Expiration** des sessions inactives depuis plus de 30 s (comparaison d'horloges, sans thread).
3. **Découpage** `split(",", 3)` : email, commande, et le reste d'un bloc (un message peut contenir des virgules).
4. **Commandes sans session** : `aide`, `inscription`, `connexion`.
5. **Vérification de session** : le compte existe (E05), il est connecté (E07), et la requête vient bien de l'IP et du port de la session (E08).
6. **Aiguillage** vers la méthode de la commande, qui vérifie ses paramètres puis répond avec `ok(...)` ou `erreur(...)`.

| Composant | Rôle |
|---|---|
| `serveur/` | `ServeurSocial` (boucle, aiguillage, 27 commandes), `Utilisateur`, `Message`, `Groupe`, `Association`, `DemandeAnonyme`, `CompteurFlood` |
| `client-moderne/` | Le client livré : `Controleur`, `Modele`, `VueConnexion`, `VuePrincipale`, `Dialogue`, `Theme`, `ReseauUDP`, `Chiffrement` |
| `client-graphique/` | Première interface (v2), un bouton par commande |
| `client-test/` | `ClientScenario` : joue plusieurs utilisateurs et compare chaque réponse à celle attendue |

---

## Protocole

Protocole **texte**, une requête par datagramme, une réponse unique du serveur :

```
Requête :  email,commande,param1,param2,...
Réponse :  serveur,commande,OK[,données]
           serveur,commande,ERR,Exx,libellé
```

**Pourquoi ce format :**
- **Texte lisible** : on peut suivre chaque échange dans la console du serveur et tester à la main.
- **L'email en tête** de chaque requête, car UDP n'a pas de connexion : le serveur associe la session à l'IP et au port du client.
- **Le serveur ne parle jamais en premier** : un client derrière un NAT ou un pare-feu reçoit toujours la réponse à sa propre requête.
  En contrepartie, c'est le client qui vient chercher ses messages (`lecture`) toutes les 10 secondes.
- **Codes d'erreur numérotés** (26) : le client sait exactement pourquoi une requête est refusée et peut afficher un message clair.

**Exemple : une demande d'ami acceptée**

```mermaid
sequenceDiagram
    participant A as Client Alice
    participant S as Serveur (UDP 3333)
    participant B as Client Bob
    A->>S: alice@mail.fr,demande_ami,bob@mail.fr
    S-->>A: serveur,demande_ami,OK,bob@mail.fr
    Note over S: invitation déposée dans la boîte de Bob
    B->>S: bob@mail.fr,lecture   (toutes les 10 s)
    S-->>B: serveur,lecture,OK,1<br/>INVITATION,alice@mail.fr,bob@mail.fr,...
    B->>S: bob@mail.fr,accepter_ami,alice@mail.fr
    S-->>B: serveur,accepter_ami,OK,alice@mail.fr
    A->>S: alice@mail.fr,lecture
    S-->>A: serveur,lecture,OK,1<br/>ACCEPTATION,bob@mail.fr,...
```

📄 **Les 27 commandes, le format de `lecture`, les 26 codes d'erreur et les constantes du serveur :** [docs/protocole.md](docs/protocole.md)

---

## Échanges anonymes chiffrés

Alice et Bob choisissent un code ensemble (de vive voix, par exemple). **Ce code ne passe jamais sur le réseau.**

```mermaid
sequenceDiagram
    participant A as Client Alice
    participant S as Serveur
    participant B as Client Bob
    Note over A,B: code commun « pizza42 » choisi hors ligne
    A->>S: anonyme_associer, SHA-256(code)
    S-->>A: OK, EN_ATTENTE
    B->>S: anonyme_associer, SHA-256(code)   (moins de 60 s après)
    S-->>B: OK, ASSOCIE
    Note over A: chiffrement XOR avec le code,<br/>sur le PC d'Alice
    A->>S: anonyme_message, empreinte, 062d3152...
    Note over S: stocke un texte illisible,<br/>sans l'auteur
    B->>S: anonyme_lecture, empreinte
    S-->>B: OK, 1, 062d3152...   (puis effacé du serveur)
    Note over B: déchiffrement avec le code :<br/>« RDV 14h salle 107 »
```

| Qui | Ce qu'il sait |
|---|---|
| Le serveur | Quels comptes sont associés, mais **ni le code ni le contenu** |
| Le destinataire | Le contenu, mais **pas qui l'a écrit** (seulement « quelqu'un qui connaît le code ») |
| Un observateur du réseau | Une empreinte SHA-256 et du texte chiffré |

<p align="center">
  <img src="docs/captures/09-message-anonyme.png" width="380" alt="Message anonyme déchiffré"><br>
  <em>Le message déchiffré chez Bob</em>
</p>

---

## Sécurité et robustesse

L'enseignant avait annoncé qu'il essaierait de « casser » l'application : **toutes les vérifications sont faites par le serveur**,
même si un client contourne l'interface.

| Menace | Protection |
|---|---|
| Usurpation (requête au nom d'un autre) | Session liée à l'IP et au port du client qui s'est connecté (**E08**) |
| Double connexion au même compte | Refusée (**E23**) ; une session inactive depuis 30 s est libérée (client planté) |
| Force brute sur un mot de passe | 5 échecs, puis compte bloqué 60 s (**E24**) |
| Flood | Plus de 20 requêtes par seconde : client ignoré 5 s (**E25**), noté une seule fois dans le journal |
| Données invalides | Format d'email, longueurs (sujet 40, corps 200), virgules interdites dans les mots de passe, datagrammes > 4096 octets rejetés, noms de commande filtrés (`[a-z_]{1,20}`) |
| Harcèlement | Blocage discret : la personne bloquée reçoit des réponses normales, mais rien n'est transmis |
| Traçabilité | Chaque tentative suspecte est notée `[SECU]` dans la console |

<p align="center">
  <img src="docs/captures/08-erreur-double-connexion.png" width="520" alt="Erreur E23"><br>
  <em>Deuxième connexion au même compte refusée par le serveur</em>
</p>

Les délais (sessions, blocages, pénalités) sont gérés **sans thread** : à chaque requête, le serveur compare l'heure actuelle
aux heures enregistrées.

---

## Le client moderne et le MVC

Le client est découpé en **Modèle / Vue / Contrôleur** :

```mermaid
flowchart LR
    U(("Utilisateur")) -->|clics, Entrée| V["Vues<br/>VueConnexion, VuePrincipale,<br/>Dialogue, Theme"]
    V -->|événements| C["Contrôleur"]
    C -->|requêtes| R["ReseauUDP<br/>+ Chiffrement"]
    R <-->|UDP 3333| S[("Serveur")]
    C -->|met à jour| M["Modèle<br/>amis, groupes,<br/>conversations, non-lus"]
    M -->|données à afficher| V
    T["javax.swing.Timer<br/>toutes les 10 s"] -->|lecture + listes| C
```

- **Modèle** : les données de la session (amis et statuts, invitations, groupes, conversations, non-lus, fil d'activité). Il ne connaît ni Swing ni le réseau.
- **Vues** : placement, couleurs et composants ; elles n'affichent que ce qu'on leur donne.
- **Contrôleur** : relie chaque clic à une méthode ; toutes les requêtes passent par `envoyer()`, qui fabrique le texte du protocole
  et gère à un seul endroit les erreurs communes (serveur muet, session expirée, flood).

**La preuve par l'exemple :** la première interface (`client-graphique/`) avait un bouton pour presque chaque commande.
Le client moderne a été entièrement refait **en une journée, sans modifier une seule ligne du serveur** : le réseau et le chiffrement
ont été repris tels quels, seuls le modèle, les vues et le contrôleur ont été réécrits.

---

## Installation et lancement

**Prérequis :** JDK 11 ou plus récent, et soit NetBeans, soit Maven.

### Avec NetBeans

1. *File → Open Project* et ouvrir `serveur`, `client-moderne` (et, si besoin, `client-test`, `client-graphique`).
2. Lancer `serveur` (*Run*). La console affiche `Serveur social demarre sur le port UDP 3333`.
3. Lancer `client-moderne` une fois par utilisateur, et saisir `127.0.0.1` comme adresse du serveur
   (ou l'adresse IP du PC serveur, en autorisant le port UDP 3333 dans son pare-feu).

### En ligne de commande (Maven)

```bash
# Terminal 1 : le serveur
cd serveur
mvn -q compile exec:java

# Terminal 2, 3, ... : un client par utilisateur
cd client-moderne
mvn -q compile exec:java
```

### Sans Maven (javac)

```bash
cd serveur
javac -encoding UTF-8 -d out $(find src -name "*.java")
java -cp out com.sae302.serveur.ServeurSocial
```

> Sur Windows, si les accents s'affichent mal dans la console, ajouter `-Dstdout.encoding=UTF-8` à la commande `java`
> (ou dans *Properties → Run → VM Options* sous NetBeans).

---

## Tests

`client-test/` contient un **client de test automatique** : il joue plusieurs utilisateurs à la fois (alice, bob, carol, dave),
envoie des requêtes au serveur et compare chaque réponse à celle attendue, **y compris les cas d'erreur**.

```bash
# 1. Serveur en mode test (délais raccourcis à quelques secondes)
cd serveur && mvn -q compile exec:java -Dexec.args="test"

# 2. Dans un autre terminal
cd client-test && mvn -q compile exec:java
```

> **Important :** le mode `test` ferme les sessions après 6 s d'inactivité. Il est réservé au client de test :
> avec un client graphique, qui lit toutes les 10 s, il faut relancer le serveur **sans** l'argument `test`.

| # | Partie | Tests |
|---|---|---:|
| 1 | Aide et inscription (email déjà pris, serveur plein, formats invalides) | 10 |
| 2 | Connexion et requêtes invalides | 10 |
| 3 | Amis (invitations, refus, limite de 4, soi-même) | 15 |
| 4 | Messages privés, accents, message à tous | 8 |
| 5 | Limite des 10 derniers messages | 15 |
| 6 | Statut | 4 |
| 7 | Accusé de lecture « Vu » | 3 |
| 8 | Amis en commun | 2 |
| 9 | Groupes (administrateur, membres, limites) | 17 |
| 10 | Blocage discret | 9 |
| 11 | Échanges anonymes chiffrés | 17 |
| 12 | Changement de mot de passe | 8 |
| 13 | Anti-force brute | 8 |
| 14 | Double connexion et expiration de session | 5 |
| 15 | Anti-flood | 2 |
| 16 | Suppression de compte et transfert d'administration | 7 |
| 17 | Robustesse (datagramme trop gros, octets au hasard, message trop long) | 4 |
| 18 | Déconnexion | 2 |
| | **Total** | **146** |

<p align="center">
  <img src="docs/captures/tests-146-sur-146.png" width="700" alt="146 tests réussis"><br>
  <em>Fin du rapport du client de test</em>
</p>

📄 Rapport complet d'une exécution : [docs/tests-146.txt](docs/tests-146.txt)

Le client de test ne vérifie pas les fenêtres : l'interface a été testée à la main avec trois utilisateurs connectés en même temps.

---

## Structure du dépôt

```
.
├── serveur/                 Serveur UDP (ServeurSocial et ses classes de données)
├── client-moderne/          Client livré : interface sombre, clic droit, notifications (MVC)
├── client-graphique/        Première interface graphique (v2)
├── client-test/             Client de test automatique (146 tests)
└── docs/
    ├── protocole.md         Les 27 commandes, les 26 codes d'erreur, les constantes
    ├── tests-146.txt        Rapport complet d'une exécution des tests
    ├── demo-client-moderne.mp4
    └── captures/
```

Chaque dossier est un projet Maven indépendant (ouvrable directement dans NetBeans).

---

## Limites et pistes d'amélioration

| Limite | Piste |
|---|---|
| Mots de passe stockés **en clair** en mémoire, comme le permettait le sujet | Stocker une empreinte salée (PBKDF2, bcrypt) |
| Le XOR avec une clé répétée est un **chiffrement pédagogique**, pas un chiffrement solide | AES-GCM, avec une clé dérivée du code commun |
| L'anonymat existe entre utilisateurs, mais le serveur connaît les deux comptes associés | Associations sans identité côté serveur |
| UDP sans retransmission : si une réponse se perd, le client affiche « le serveur ne répond pas » | Numéros de requête et renvoi automatique |
| Pas d'historique : une conversation déjà lue disparaît à la déconnexion | Commande `historique`, ou sauvegarde locale côté client |
| Impossible de quitter ou de supprimer un groupe soi-même | Commande `quitter_groupe` (la logique de transfert d'administrateur existe déjà) |
| Les compteurs anti-flood ne sont jamais supprimés de la `HashMap` | Les purger avec les sessions expirées |
| Les messages arrivent avec 10 s de retard au maximum (lecture périodique) | Réduire la période, ou notifier le client (ce que le sujet excluait) |

---

## English summary

**NetSocial** is a small social network built in one week by a team of three, as part of a 2nd-year networking degree
(BUT Réseaux & Télécommunications, France).

- **Server:** a single-threaded Java UDP server (port 3333) that keeps everything in RAM: accounts, friendships,
  10-message mailboxes, groups with an administrator, and **anonymous encrypted exchanges** between two users sharing a secret code
  (only its SHA-256 hash and XOR-encrypted text ever reach the server).
- **Protocol:** plain-text `email,command,params` requests and `server,command,OK|ERR,code` replies:
  27 commands and 26 error codes, documented in [docs/protocole.md](docs/protocole.md) (French).
- **Security:** sessions bound to IP and port, double-login refusal, brute-force lockout, flood protection,
  input validation and a security log, all enforced server-side.
- **Client:** a Swing desktop client with a modern dark UI (right-click menus, notifications, read receipts, unread badges),
  built with MVC. It was rewritten in one day without touching the server.
- **Tests:** an automated client plays several users and checks every reply: **146/146 passing**.

**Run it:** `cd serveur && mvn compile exec:java`, then `cd client-moderne && mvn compile exec:java` once per user (server address `127.0.0.1`).
