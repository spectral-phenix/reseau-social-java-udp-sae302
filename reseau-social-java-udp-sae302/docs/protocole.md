# Protocole applicatif NetSocial

Protocole texte au-dessus d'UDP (port **3333**), encodé en **UTF-8**.
Un datagramme = une requête ; le serveur répond **toujours une seule fois** et ne parle jamais de lui-même.

[← Retour au README](../README.md)

---

## Format

**Requête (client → serveur)**

```
email,commande,param1,param2,...
```

**Réponse (serveur → client)**

```
serveur,commande,OK[,données...]
serveur,commande,ERR,Exx,libellé
```

- Le serveur découpe la requête avec `split(",", 3)` : email, commande, puis le reste d'un bloc.
  Chaque commande découpe ensuite ce reste à sa façon : le **dernier champ peut contenir des virgules**
  (corps d'un message).
- Les listes sont séparées par `;`. Dans une liste, les champs d'un élément sont séparés par `:` (et `/` pour les membres d'un groupe).
- Les réponses sur plusieurs lignes (`lecture`, `anonyme_lecture`) commencent par une ligne d'en-tête
  `serveur,commande,OK,n` suivie de `n` lignes.
- Si un client envoie plus de 20 requêtes dans la même seconde, il reçoit `serveur,?,ERR,E25,...`
  (le serveur ne lit même pas la commande) et il est ignoré pendant 5 s.

---

## Les 27 commandes

### Sans session (3)

| Commande | Syntaxe | Réponse OK |
|---|---|---|
| `aide` | `x,aide` | `serveur,aide,OK,aide;inscription;...` (liste des commandes) |
| `inscription` | `email,inscription,mdp` | `serveur,inscription,OK` |
| `connexion` | `email,connexion,mdp` | `serveur,connexion,OK` (la session est liée à l'IP et au port du client) |

### Compte (4)

| Commande | Syntaxe | Réponse OK |
|---|---|---|
| `deconnexion` | `email,deconnexion` | `serveur,deconnexion,OK` |
| `suppression` | `email,suppression,mdp` | `serveur,suppression,OK` : efface le compte et toutes ses traces |
| `changer_mdp` | `email,changer_mdp,ancien,nouveau` | `serveur,changer_mdp,OK` |
| `statut` | `email,statut,EN_LIGNE\|ABSENT\|NE_PAS_DERANGER` | `serveur,statut,OK,ABSENT` |

### Amis (10)

| Commande | Syntaxe | Réponse OK |
|---|---|---|
| `demande_ami` | `email,demande_ami,ami` | `serveur,demande_ami,OK,ami` |
| `accepter_ami` | `email,accepter_ami,inviteur` | `serveur,accepter_ami,OK,inviteur` |
| `refuser_ami` | `email,refuser_ami,inviteur` | `serveur,refuser_ami,OK,inviteur` (l'inviteur n'est pas prévenu) |
| `supprimer_ami` | `email,supprimer_ami,ami` | `serveur,supprimer_ami,OK,ami` (des deux côtés) |
| `liste_amis` | `email,liste_amis` | `serveur,liste_amis,OK,bob@mail.fr:EN_LIGNE;carol@mail.fr:HORS_LIGNE` |
| `amis_communs` | `email,amis_communs,ami` | `serveur,amis_communs,OK,carol@mail.fr` (seulement avec un ami) |
| `invitations` | `email,invitations` | `serveur,invitations,OK,alice@mail.fr;dave@mail.fr` |
| `bloquer` | `email,bloquer,utilisateur` | `serveur,bloquer,OK,utilisateur` (blocage discret) |
| `debloquer` | `email,debloquer,utilisateur` | `serveur,debloquer,OK,utilisateur` (l'amitié n'est pas recréée) |
| `vu` | `email,vu,ami` | `serveur,vu,OK` : prévient l'ami que ses messages ont été lus |

### Messages (2)

| Commande | Syntaxe | Réponse OK |
|---|---|---|
| `message` | `email,message,destinataire,sujet,corps` | `serveur,message,OK,n` (nombre de destinataires ; `destinataire` = un ami ou `TOUS`) |
| `lecture` | `email,lecture` | `serveur,lecture,OK,n` puis `n` lignes (voir ci-dessous) |

### Groupes (5)

| Commande | Syntaxe | Réponse OK |
|---|---|---|
| `creer_groupe` | `email,creer_groupe,nom` | `serveur,creer_groupe,OK,nom` (le créateur devient administrateur) |
| `ajouter_membre` | `email,ajouter_membre,groupe,ami` | `serveur,ajouter_membre,OK,groupe,ami` (administrateur, et seulement un ami) |
| `retirer_membre` | `email,retirer_membre,groupe,membre` | `serveur,retirer_membre,OK,groupe,membre` (administrateur) |
| `message_groupe` | `email,message_groupe,groupe,sujet,corps` | `serveur,message_groupe,OK,n` |
| `liste_groupes` | `email,liste_groupes` | `serveur,liste_groupes,OK,projet:alice@mail.fr:alice@mail.fr/bob@mail.fr` (nom:admin:membres) |

### Échanges anonymes chiffrés (3)

| Commande | Syntaxe | Réponse OK |
|---|---|---|
| `anonyme_associer` | `email,anonyme_associer,empreinte` | `serveur,anonyme_associer,OK,EN_ATTENTE` puis `ASSOCIE` pour le second |
| `anonyme_message` | `email,anonyme_message,empreinte,message_chiffre_hexa` | `serveur,anonyme_message,OK` |
| `anonyme_lecture` | `email,anonyme_lecture,empreinte` | `serveur,anonyme_lecture,OK,n` puis `n` messages chiffrés (effacés à la lecture) |

`empreinte` = SHA-256 du code commun (64 caractères hexadécimaux). Le code lui-même ne passe jamais sur le réseau.

---

## Réponse à `lecture`

```
serveur,lecture,OK,3
MESSAGE,bob@mail.fr,alice@mail.fr,Message,Salut, ça va ?
INVITATION,dave@mail.fr,alice@mail.fr,Demande d'ami,dave@mail.fr veut devenir ton ami
VU,bob@mail.fr,alice@mail.fr,Lu,messages lus
```

Chaque ligne : `type,origine,destinataire,sujet,corps`.

| Type | Signification |
|---|---|
| `MESSAGE` | Message privé (destinataire = moi), à tous (`TOUS`) ou de groupe (`#groupe`) |
| `INVITATION` | Quelqu'un m'a envoyé une demande d'ami |
| `ACCEPTATION` | Ma demande d'ami a été acceptée |
| `GROUPE` | J'ai été ajouté à un groupe |
| `ANONYME` | Association anonyme établie, ou message anonyme en attente (origine = `anonyme`) |
| `VU` | Un ami a lu mes messages |

Le serveur ne renvoie que les messages **non lus**, puis les marque comme lus.
La boîte garde au plus **10 messages** : quand elle est pleine, le plus ancien est supprimé.

---

## Les 26 codes d'erreur

| Code | Libellé |
|---|---|
| E01 | requête mal formée ou valeur invalide |
| E02 | commande inconnue |
| E03 | email déjà utilisé |
| E04 | serveur plein (4 utilisateurs max) |
| E05 | utilisateur inconnu |
| E06 | mot de passe incorrect |
| E07 | non connecté |
| E08 | session ouverte sur un autre client |
| E09 | déjà ami |
| E10 | invitation déjà en cours |
| E11 | aucune invitation de cet utilisateur |
| E12 | liste d'amis pleine (4 max) |
| E13 | cet utilisateur n'est pas votre ami |
| E14 | groupe déjà existant |
| E15 | groupe inconnu |
| E16 | réservé à l'administrateur du groupe |
| E17 | non membre du groupe |
| E18 | limite atteinte |
| E19 | déjà membre du groupe |
| E20 | action impossible sur soi-même |
| E21 | code commun inconnu |
| E22 | code commun déjà utilisé |
| E23 | compte déjà connecté sur un autre client |
| E24 | compte bloqué temporairement (trop d'échecs) |
| E25 | trop de requêtes |
| E26 | vous avez bloqué cet utilisateur |

---

## Constantes du serveur

| Paramètre | Valeur normale | Mode `test` |
|---|---|---|
| Utilisateurs / amis / groupes / membres par groupe | 4 / 4 / 4 / 4 | identique |
| Messages par boîte | 10 | identique |
| Sujet / corps | 40 / 200 caractères | identique |
| Taille max d'un datagramme | 4096 octets | identique |
| Expiration d'une session sans requête | 30 s | 6 s |
| Délai pour saisir le même code anonyme | 60 s | 3 s |
| Blocage après 5 mauvais mots de passe | 60 s | 3 s |
| Pénalité anti-flood (> 20 requêtes/s) | 5 s | 2 s |
