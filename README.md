# CitizenVoice — chat vocal natif

Chat vocal de proximité pour **Minecraft Java 1.21.1 / NeoForge 21.1.215**, sans Simple Voice Chat et sans navigateur.

## État des plateformes

| Plateforme | État |
|---|---|
| PC Java avec `citizenvoice.jar` | **Pris en charge** : micro, haut-parleurs et audio spatial directement dans Minecraft |
| Bedrock via Geyser (Xbox, PlayStation, Switch, mobile) | **Pas encore pris en charge en vocal** : aucun client audio natif compatible n'est disponible dans cette version |

**Aucun site web n'est démarré.** Aucun QR code, lien, code de connexion ou navigateur n'est demandé aux joueurs Bedrock. Le serveur ne réserve plus de port HTTP/HTTPS pour CitizenVoice.

## Installation Java

1. Installer `citizenvoice.jar` dans le dossier `mods` du serveur.
2. Installer le même mod sur chaque client Java qui souhaite utiliser le vocal.
3. Démarrer le serveur et rejoindre avec le client moddé.

Le serveur et les clients doivent utiliser Minecraft 1.21.1 et NeoForge 21.1.215 (ou une version compatible de la même branche).

## Commandes et touches

| Touche | Action |
|---|---|
| **V** | Réglages du micro et du son |
| **Verr. Maj** | Appuyer pour parler (si ce mode est choisi) |
| **B** | Chuchoter |
| **M** | Couper / réactiver le micro |

- Portée normale par défaut : **20 blocs**.
- Portée du chuchotement par défaut : **3 blocs**.
- `/voix` : état et aide du vocal selon la plateforme.
- `/voix statut` : état du vocal (admin).
- `/voix prive <joueur>` : voix privée d'un admin en service vers un joueur. Seul ce joueur entend l'admin,
  à n'importe quelle distance, sans être prévenu ni voir qui lui parle (surprise RP). Il continue de parler
  normalement aux joueurs autour de lui, et l'admin l'entend partout pendant l'appel. La voix de l'admin
  n'est envoyée nulle part ailleurs (ni aux autres joueurs, ni au pont Discord).
- `/voix prive stop` : l'admin termine la voix privée (le joueur visé ne peut pas, il ne sait pas qu'elle existe).
- `/voix recharger` : recharger les distances sans redémarrer de serveur web.

## Configuration

Fichier : `config/citizenvoice/citizenvoice.properties`

```properties
version_config=3
distance=20.0
distance_chuchotement=3.0
```

## Bedrock : limite technique

Geyser traduit le protocole de jeu, mais ne donne pas au serveur un accès au microphone ni un canal vocal natif côté client Bedrock. Les addons de ressources Bedrock ne peuvent pas, à eux seuls, ajouter un client microphone/audio réseau comparable au mod NeoForge.

Le support vocal Bedrock nécessitera un composant client natif autorisé et compatible avec chaque plateforme. Tant que ce composant n'existe pas, CitizenVoice indique clairement l'indisponibilité et ne redirige plus les joueurs vers un site web.

## API micro partagée pour les mods Citizen

Les mods compatibles peuvent observer les trames PCM 16 kHz du micro déjà ouvert par CitizenVoice avec `CitizenVoiceClient.setCommandCapture(Consumer<short[]>)`, puis arrêter l'observation avec `clearCommandCapture()`. Cette API ne crée pas une seconde capture audio et ne transmet pas les trames au réseau par elle-même.

## Noms RP

CitizenVoice affiche le nom RP des joueurs (Citizen Personnage, ou le surnom donné par un admin avec Citizen Noms) :
indicateur « qui parle » en haut à gauche, messages de voix privée côté admin et `/voix statut` (le pseudo Minecraft est ajouté
entre parenthèses pour les admins). Sans nom RP, le pseudo Minecraft est utilisé.

## Appuyer pour parler dans les menus

La touche « Appuyer pour parler » (et « Chuchoter ») marche aussi quand un menu est ouvert : inventaire, coffre,
carte, menu pause, menus des mods Citizen... Seule exception : pendant la saisie dans une zone de texte (chat,
panneau, recherche), une touche de lettre/chiffre/espace ne fait pas parler. Les touches comme Verr. Maj, Alt ou
un bouton de souris marchent partout.
