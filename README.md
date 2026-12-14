# KanaQuiz

Application Android pour apprendre les hiragana, les katakana et les kanji.

Projet réalisé à l'ENSSAT par Matteo Gaillard et Alan Dely.

## Documentation

[Documentation du projet](documentation.md)

## Fonctionnalités

- Fiches des caractères avec lecture à voix haute
- Quiz de 10 questions à 4 choix, avec aide et voix en option
- Grade calculé à partir des derniers résultats
- Courbe de progression
- Battle à deux sur le même téléphone (TP3)
- Battle en ligne entre deux téléphones, compatible avec les autres groupes (TP3)

## Interface

L'app est présentée comme un réseau ferré japonais. Chaque type de caractères est une ligne : H pour les hiragana, K pour les katakana, J pour les kanji. Un caractère s'affiche sur un panneau de gare, avec ses voisins dans la bande de couleur. Les grades sont des stations : sur l'accueil, la pointe du train marque l'avancement vers le grade suivant. Les kana n'ont qu'un grade, les kanji en ont huit. Les questions d'un quiz sont des arrêts, et le résultat un ticket poinçonné.

Les couleurs sont fixes : les couleurs dynamiques d'Android remplaceraient celles des lignes. La police [Barlow](https://github.com/jpt/barlow) est distribuée sous licence SIL Open Font License 1.1, incluse dans `app/src/main/assets/licenses/`.

## Technique

Kotlin, Jetpack Compose, Room, Android TextToSpeech. Android 7.0 minimum.

```
app/src/main/java/.../mgaillar_adely/
├── business/   génération des quiz, calcul du grade, battle, protocole en ligne
├── data/       lecture des JSON, base Room, client du serveur websocket
├── tts/        synthèse vocale
└── ui/         écrans Compose
```

## Calcul du grade

Le grade est calculé séparément pour les hiragana, les katakana et les kanji, sur les 20 derniers quiz du type concerné.

Un niveau est validé avec au moins 3 quiz de ce niveau et une moyenne d'au moins 8/10. Un quiz fait avec l'aide compte pour 80 % de son score.

La partie entière du grade est le plus haut niveau validé. La partie décimale indique l'avancement vers le niveau suivant :

```
fraction = min(moyenne / 8, n / 3, 1)
grade    = validé + fraction × (suivant − validé)
```

`n` et `moyenne` portent sur les quiz du niveau suivant.

Exemple : le niveau 1 est validé et deux quiz de niveau 2 ont une moyenne de 8/10. La fraction vaut 2/3, le grade 1,67.

Seuls les derniers résultats comptent, pour que le grade reflète le niveau actuel. Réviser un niveau facile ne le fait pas baisser, car chaque niveau a sa propre moyenne.

## Lancer le projet

Ouvrir le dossier dans Android Studio, ou utiliser le JDK d'Android Studio en ligne de commande :

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :app:assembleDebug
```

## Tests

```sh
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

`connectedDebugAndroidTest` désinstalle l'application à la fin : l'historique des quiz de l'appareil est perdu.

`SeedFakeResultsTest` ajoute des résultats factices en base et `CleanFakeResultsTest` les retire.

## Battle en ligne

Le mode suit le protocole commun de la promo : [WEBSOCKET_PROTOCOL_v3.md](../TP-prof/protocol/WEBSOCKET_PROTOCOL_v3.md) (dossier `TP-prof/protocol`, hors du dépôt).

- L'hôte crée la room, génère les 10 questions de kanji, corrige les réponses et envoie les scores.
- Le client rejoint la room, affiche les questions et envoie ses réponses.
- Une question vaut 1 point par joueur, sans bonus de rapidité. Seule la première réponse compte.
- Si l'adversaire quitte en cours de partie, l'autre gagne.
- Le résultat d'une partie terminée est enregistré dans la progression, comme un quiz solo. Une partie interrompue ne compte pas.

### Configuration : fichier `.env`

Les identifiants du serveur ne sont pas versionnés. Avant de compiler, créer un fichier `.env` à la racine du projet, à côté de `settings.gradle.kts` :

```
WS_URL=https://websockets-481512577946.europe-west9.run.app/
WS_CLIENT_ID=<clientId>
WS_CLIENT_SECRET=<clientSecret>
WS_ROOM_NAME=kanaquiz
WS_USER_NAME=<pseudo par défaut>
```

Gradle lit ce fichier et place les valeurs dans `BuildConfig`. Il faut recompiler après chaque modification. Sans `.env`, l'application compile, mais l'écran « Battle en ligne » affiche « Identifiants du serveur absents ».

Le secret se retrouve dans l'APK : ne pas publier l'APK.

### Tester à deux téléphones

1. Chacun récupère le projet, crée le même `.env` et installe l'application sur son téléphone.
2. Les deux téléphones doivent avoir accès à Internet.
3. Sur les deux téléphones, ouvrir « Battle en ligne ». L'écran de menu apparaît une fois connecté au serveur.
4. Téléphone A (hôte) : choisir le niveau et le type de question, puis « Créer et attendre un adversaire ».
5. Téléphone B (client) : appuyer sur « Actualiser », puis sur le nom de la room.
6. La partie démarre seule : `join`, `joinACK`, `ready`, `start_game`.
7. Chacun répond. La correction s'affiche quand les deux ont répondu, puis la question suivante arrive 2,5 s plus tard.
8. Après la 10e question, chaque téléphone affiche le gagnant et les scores.

Si deux paires testent en même temps, chaque hôte doit donner un nom de room différent.

Pour tester l'abandon : quitter l'écran sur un téléphone en cours de partie. L'autre affiche « L'adversaire a quitté la partie » et gagne.

### En cas de problème

| Message | Cause probable |
| --- | --- |
| « Connexion refusée (403) » | `WS_CLIENT_ID` ou `WS_CLIENT_SECRET` incorrect, ou compte pas encore activé par l'enseignant |
| « Identifiants du serveur absents » | `.env` manquant ou vide, ou application pas recompilée |
| « Connexion impossible » | pas d'accès Internet, ou serveur indisponible |
| La room n'apparaît pas | elle contient déjà 2 joueurs, ou il faut appuyer sur « Actualiser » |

## Données

Les kanji et leurs informations viennent de [kanji-data](https://github.com/davidluzgouveia/kanji-data).
