# Documentation de KanaQuiz

Projet Android réalisé à l’ENSSAT par Matteo Gaillard et Alan Dely.

## Utilisation de l’IA pour générer le code

**Taux de code généré par IA: 60%**

Pour établir ce taux, le binôme peut rapporter le nombre de lignes de code issues de propositions de l’IA, y compris celles conservées après retouche, au nombre total de lignes de code Kotlin de l’application et de ses tests. Ce périmètre exclut les données JSON, les fichiers générés par Gradle et la documentation. Si le décompte est approximatif, le pourcentage doit être présenté comme une estimation et accompagné d’une brève description des parties concernées.

Ce document a été rédigé avec l’aide de Codex. L’historique Git ne suffit pas à déterminer la part du code générée par IA.

## Fonctionnalités

- **Apprentissage** — fiches pour réviser les hiragana, les katakana et les kanji, avec lecture à voix haute en japonais.
- **Quiz solo** — dix questions à quatre choix avec des options d’aide et de lecture audio. Pour les kanji, le niveau sélectionné inclut les caractères des grades inférieurs.
- **Progression** — historique local et courbe pour chaque famille de caractères. Le grade correspond au plus haut niveau validé parmi les vingt derniers résultats de la famille. Il faut au moins trois quiz au niveau considéré et une moyenne d’au moins 8/10. Un quiz réalisé avec l’aide compte pour 80 % de son score. La note affichée indique la moyenne au niveau suivant lorsqu’il reste un grade à valider.
- **Battle locale** — deux joueurs répondent au même quiz sur un téléphone, avec un score individuel.
- **Battle en ligne** — deux joueurs se rejoignent dans un salon. L’hôte génère le quiz de kanji, corrige les réponses et transmet les scores. Les résultats des parties terminées sont enregistrés localement. Le mode utilise le protocole v3 commun à la promotion.

## Interface

L’application reprend la signalétique des trains japonais. Chaque famille de caractères est une ligne de couleur, chaque caractère un panneau de gare avec ses voisins, chaque grade une station. Les dix questions d’un quiz sont des arrêts et le résultat un ticket poinçonné.

Ce choix a un intérêt pédagogique : un panneau de gare associe déjà un nom japonais à sa lecture. Pendant un quiz, les caractères voisins sont masqués, car ils aideraient à deviner la réponse. Les bonnes et mauvaises réponses sont signalées par un symbole en plus de la couleur.

Les couleurs dynamiques d’Android sont désactivées pour garder celles des lignes. Les composants communs sont dans `ui/components/RailComponents.kt` et le thème clair ou sombre dans `ui/theme/`.

## Architecture et choix techniques

| Partie | Responsabilité |
| --- | --- |
| `ui/` | Écrans Jetpack Compose et composants Material 3. Les ViewModels exposent l’état des écrans via `StateFlow` et traitent les actions de l’utilisateur. |
| `business/` | Génération des questions, déroulement des quiz et des battles, calcul du grade et échanges du protocole en ligne. |
| `data/` | Chargement des caractères depuis les fichiers JSON embarqués, stockage des résultats avec Room et connexion au serveur avec Socket.IO. |
| `tts/` | Lecture japonaise avec le service Android `TextToSpeech`. |

La logique du quiz et du grade est indépendante des écrans Compose. Cela permet de tester les règles avec JUnit et de partager la logique de quiz entre les modes solo et battle locale. L’utilisation de fichiers JSON embarqués rend les fiches et les quiz accessibles hors ligne. Room conserve l’historique sur l’appareil entre deux lancements et sert de source commune pour les écrans de résultats et de progression. La lecture audio dépend de la disponibilité d’une voix japonaise sur l’appareil.

## Compilation et tests

Le projet est écrit en Kotlin et utilise Gradle via le wrapper fourni. Il cible Android 7.0 au minimum (API 24) et se compile avec le SDK Android 37. Le daemon Gradle utilise Java 25.

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

Les tests unitaires couvrent notamment la génération des quiz, les règles de partie, le calcul du grade et le protocole réseau. Les tests instrumentés vérifient notamment le parcours du quiz dans Compose et le stockage Room. Ils nécessitent un émulateur ou un appareil connecté.

La battle en ligne nécessite un accès Internet et les identifiants du serveur lors de la compilation. La configuration se trouve dans le [README](README.md#battle-en-ligne).