# Architecture — YA Coach (MVP)

## Vue d'ensemble

Application Android native (Kotlin, Jetpack Compose), 100 % locale : aucune vidéo n'est enregistrée
ni envoyée ; seuls des résultats numériques de séance sont stockés sur l'appareil (Room/SQLite).

```mermaid
flowchart LR
    subgraph Appareil Android
        CAM[CameraX<br/>Preview + ImageAnalysis<br/>640x480, KEEP_ONLY_LATEST] --> FA[FrameAnalyzer<br/>rotation, miroir, limite FPS]
        FA --> PD[PoseDetector<br/>MediaPipe Pose Landmarker<br/>LIVE_STREAM, GPU→CPU]
        PD -->|PoseFrame 33 points + visibilité| VM[SessionViewModel]
        VM --> AN[ExerciseAnalyzer<br/>Squat / Pompe / Fente]
        subgraph analysis
            AN --> QC[FrameQualityChecker<br/>cadrage, visibilité, distance]
            AN --> SS[SideSelector<br/>côté le plus visible]
            AN --> GE[Geometry + EmaFilter<br/>angles 2D, inclinaisons]
            AN --> RC[RepCounter<br/>machine à états + hystérésis]
            AN --> RU[Règles techniques<br/>seuils configurables par niveau]
        end
        AN --> FE[FeedbackEngine<br/>priorité, persistance, anti-répétition]
        FE --> UI[SessionScreen<br/>squelette, compteur, consignes]
        FE --> TTS[FeedbackSpeaker<br/>synthèse vocale FR optionnelle]
        VM -->|fin de séance| REPO[MotionRepository]
        REPO --> DB[(Room<br/>profile, sessions, reps)]
        DB --> HIS[Accueil / Historique / Résumé<br/>graphiques, comparaison, export CSV]
    end
```

## Modules (package `ma.motioncoach.ai`)

| Package | Rôle | Fichiers principaux |
|---|---|---|
| `camera` | Conversion des images CameraX en bitmaps droits, limitation du débit | `FrameAnalyzer.kt` |
| `pose` | Inférence MediaPipe, mesure du temps d'inférence | `PoseDetector.kt` |
| `biomechanics` | Modèle de pose (33 points BlazePose), angles articulaires, lissage, choix du côté | `PoseModel.kt`, `Geometry.kt`, `SideSelector.kt` |
| `analysis` | Qualité d'image, comptage, règles par exercice, résumé | `RepCounter.kt`, `RepExerciseAnalyzer.kt`, `SquatAnalyzer.kt`, `PushUpAnalyzer.kt`, `LungeAnalyzer.kt`, `ExerciseConfigs.kt`, `SessionSummary.kt` |
| `feedback` | Choix du message à afficher/dire, codes indépendants de la langue | `Feedback.kt`, `FeedbackSpeaker.kt` |
| `data` | Persistance locale, export CSV | `Entities.kt`, `Dao.kt`, `AppDatabase.kt`, `Repository.kt` |
| `ui` | Écrans Compose, navigation, thème, libellés FR | `screens/`, `session/`, `AppNavigation.kt`, `Labels.kt` |

Le moteur d'analyse (`biomechanics`, `analysis`, `feedback`) est du Kotlin pur, sans dépendance
Android : il est testé sur JVM avec des poses synthétiques dont les angles sont connus
(`app/src/sharedTest/.../SyntheticPose.kt`).

## Ajouter un exercice

1. Ajouter une valeur à `ExerciseType`, les métriques (`Metric`) et erreurs (`Fault`) nécessaires.
2. Créer une `XxxConfig` (seuils par niveau) dans `ExerciseConfigs.kt`.
3. Hériter de `RepExerciseAnalyzer` : définir les points requis, la métrique principale (angle qui
   pilote le comptage), les règles « pendant le mouvement » et « en fin de répétition ».
4. Ajouter les libellés dans `res/values/strings.xml` et l'entrée du catalogue dans `ui/Labels.kt`.
5. Ajouter des tests unitaires avec des poses synthétiques.

## Langues

Toutes les chaînes visibles sont dans `res/values/strings.xml` (français). L'analyse produit des
codes (`FeedbackCode`, `Fault`) et non du texte : l'arabe s'ajoute avec `res/values-ar/strings.xml`
(`supportsRtl="true"` est déjà activé dans le manifeste ; la voix TTS devra passer en `ar`).
