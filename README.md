# Citizen Voix

Chat vocal de proximité du serveur Citizen, **sans Simple Voice Chat** et sans aucune dépendance.

NeoForge 21.1.215 · Minecraft 1.21.1 · Java 21

## Qui utilise quoi
| Plateforme | Comment |
|---|---|
| **PC Java** | le mod `citizenvoice.jar` dans le dossier `mods` du joueur — aucune page web |
| **Xbox, PlayStation, Switch, téléphone, tablette** (via Citizen Bedrock) | page web envoyée automatiquement dans le chat |
| **Serveur** | le même `citizenvoice.jar` dans `mods/` : il relie tout le monde |

Tout le monde s'entend : PC ↔ PC, PC ↔ console, console ↔ console.
Distances : **20 blocs** en voix normale, **3 blocs** en chuchotant (`distance` et `distance_chuchotement`
dans `config/citizenvoice/citizenvoice.properties` côté serveur).

## Joueur PC
| Touche (modifiable dans Options → Contrôles) | Action |
|---|---|
| **V** | menu des réglages : micro, sortie son, mode, sensibilité, amplification, volume, test du micro, réducteur de bruit |
| **Verr. Maj** | appuyer pour parler (si ce mode est choisi) |
| **B** (maintenir) | chuchoter (3 blocs) |
| **M** | couper / réactiver le micro |

En haut à gauche de l'écran : « Tu parles », « Micro coupé » et les noms des joueurs que tu entends.
Réglages enregistrés dans `config/citizenvoice-client.properties`.

**Réducteur de bruit parasite** (activé par défaut, désactivable dans le menu V) : retire le bruit de fond constant
(ventilateur, souffle, bourdonnement électrique) en le mesurant en continu ; ~15 dB de bruit en moins, 16 ms de retard.

## Joueur console / téléphone
- **QR code** : tant que le joueur console n'est pas connecté au chat vocal, une carte avec un QR code apparaît dans
  sa main gauche (le code à 6 chiffres est écrit en dessous), et le lien + le code restent affichés au-dessus de sa
  barre d'objets. Il scanne avec son téléphone : la page s'ouvre avec le code déjà rempli. Tout disparaît dès qu'il est
  connecté. La carte est seulement affichée (pas un vrai objet) et n'apparaît que si la main gauche est vide.
  Jamais affiché aux joueurs PC. Désactivable : `qr_console=false` dans la config serveur.
- 10 s après la connexion : adresse + code à 6 chiffres dans le chat (`/voix` pour un nouveau code).
- Sur la page : micro auto ou appuyer pour parler, chuchoter, haut-parleur, anti-bruit (celui du téléphone, désactivable), couper le micro, sourdine, volume,
  liste des joueurs à portée avec qui parle.

## Commandes admin (niveau 2)
- `/voix codes` : tous les codes encore valables (pseudo → code)
- `/voix voir <joueur>` : le code d'un joueur, sans le lui envoyer (s'il n'en a pas, un nouveau est créé pour toi seul)
- `/voix code <joueurs>` : nouveau code envoyé au joueur **et** affiché pour toi
- `/voix statut` · `/voix deconnecter <joueur>` · `/voix recharger`

Cliquer sur un code dans le chat le copie.

### Appel privé (admins)
- `/voix prive <joueur>` : réservé aux admins **en service** (`/cadmin` ON, ou vrai OP). L'admin et le joueur
  s'entendent à plein volume, à n'importe quelle distance (même dans une autre dimension), et **personne d'autre
  ne les entend**. Ils continuent d'entendre les joueurs autour d'eux.
- Rappel « 🔒 Appel privé avec … » affiché au-dessus de la barre d'objets (et sur la page web pour la console).
- `/voix prive stop` (admin ou joueur) pour terminer. Fin automatique si l'un se déconnecte ou si l'admin
  repasse hors service.

## Serveur
- Port du site : **30053** (`port=` dans la config). HTTPS obligatoire pour le micro des navigateurs :
  certificat auto-signé généré automatiquement (avertissement à la 1re visite → « Paramètres avancés » → « Continuer »),
  ou vrai certificat `.p12` via `certificat=` / `certificat_mot_de_passe=`.
- Détection des joueurs console : nécessite Citizen Bedrock sur le serveur.
- Bande passante : ~16 Ko/s par joueur qui parle (µ-law 16 kHz) vers chaque joueur PC à portée.

## Limites connues
- iPhone : la page perd le micro quand on passe dans Minecraft sur le même téléphone → 2e appareil conseillé.
- Edge sur Xbox : micro pas garanti → utiliser un téléphone à côté de la console.
- Pas d'annulation d'écho : casque conseillé.


### API micro partagé pour les mods Citizen

Les mods compatibles peuvent observer les trames PCM 16 kHz du micro déjà ouvert par CitizenVoice avec `CitizenVoiceClient.setCommandCapture(Consumer<short[]>)`, puis arrêter l'observation avec `clearCommandCapture()`. Cette API ne crée pas une seconde capture audio et ne transmet pas les trames au réseau par elle-même.
