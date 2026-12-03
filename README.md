# YA Coach — application Android d’analyse du mouvement

**Auteur : Youssef Allouani** — « YA » = Youssef Allouani. Version 1.0.0.

Application Android qui analyse un mouvement de musculation **par la caméra du téléphone**, détecte
les points clés du corps (MediaPipe Pose Landmarker), calcule les angles articulaires, compte les
répétitions et donne des consignes correctives simples en temps réel. Projet de mémoire de Master
(Transformation digitale et technologies du sport).

> **Avertissement** : prototype de recherche. Les seuils sont des valeurs heuristiques par défaut, non
> validées scientifiquement. L'application ne détecte pas toutes les erreurs techniques, ne prévient pas
> les blessures et ne remplace pas un coach ou un professionnel de santé.

## Fonctionnalités

| Fonction | État |
|---|---|
| Accueil, profil (nom, niveau, voix, GPU, modèle), bibliothèque d'exercices, consignes de placement | implémenté |
| Caméra (avant/arrière) + squelette superposé en temps réel | implémenté |
| **Squat** : angle genou/hanche, inclinaison tronc et tibia, comptage, 3 règles (amplitude, buste penché, vitesse de descente) | implémenté — prioritaire |
| Pompes : alignement du corps (bassin affaissé / trop haut), amplitude, vitesse | implémenté |
| Fentes avant : amplitude, inclinaison et stabilité du tronc, vitesse | implémenté |
| Contrôle du cadrage et de la confiance (personne absente, articulations cachées, trop près / trop loin) | implémenté |
| Consigne visuelle + synthèse vocale française optionnelle, anti-répétition des messages | implémenté |
| Résumé de séance (mesures objectives, score expérimental, erreurs, comparaison avec la séance précédente, détail par répétition, latence/FPS) | implémenté |
| Historique local (Room), graphiques de progression, suppression des données, export CSV | implémenté |
| Arabe | prévu (structure prête : chaînes externalisées, RTL activé) |

Aucune vidéo n'est enregistrée ni envoyée : l'analyse est faite sur l'appareil et seuls les résultats
numériques sont sauvegardés localement.

## Stack

Kotlin 2.0 · Jetpack Compose (Material 3) · CameraX 1.4 · MediaPipe Tasks Vision 0.10.26 (Pose Landmarker
lite/full) · Room 2.6 · Navigation Compose · JUnit 4. minSdk 24 (Android 7.0), targetSdk 35.

Documentation détaillée :
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — schéma d'architecture, modules, ajout d'un exercice
- [docs/ALGORITHMS.md](docs/ALGORITHMS.md) — calcul des angles, machine à états, règles et seuils, limites
- [docs/VALIDATION_PROTOCOL.md](docs/VALIDATION_PROTOCOL.md) — protocole expérimental pour le mémoire
- [docs/TEST_REPORT.md](docs/TEST_REPORT.md) — tests exécutés et résultats réels

## Compiler

Prérequis : JDK 17, Android SDK (platform 35, build-tools 35), accès Internet au premier build
(dépendances + téléchargement automatique des modèles MediaPipe `pose_landmarker_lite/full.task`
dans `app/src/main/assets/`). Android Studio (Ladybug ou plus récent) fonctionne directement : *Open* → dossier du projet.

```bash
# en ligne de commande (créer local.properties avec sdk.dir=/chemin/vers/android-sdk si besoin)
./gradlew :app:assembleDebug          # APK : app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease        # APK signé : app/build/outputs/apk/release/app-release.apk
./gradlew :app:testDebugUnitTest      # tests unitaires JVM
./gradlew :app:connectedDebugAndroidTest   # tests instrumentés (émulateur ou téléphone branché)
```

### Signature de la version release

L'APK release est signé avec la clé `yacoach-release.jks` (alias `yacoach`). Ni la clé ni les mots de passe ne
sont dans le dépôt. Créer un fichier `keystore.properties` à la racine (ou indiquer son chemin via la variable
`YACOACH_KEYSTORE_PROPS`) :

```properties
storeFile=/chemin/vers/yacoach-release.jks
storePassword=...
keyAlias=yacoach
keyPassword=...
```

Sans ce fichier, `assembleRelease` produit un APK non signé. **Conserver la clé** : elle est nécessaire pour
publier des mises à jour (Google Play refuse une mise à jour signée avec une autre clé).

## Installer et essayer

1. Activer le *mode développeur* et le *débogage USB* sur le téléphone (ou autoriser l'installation d'APK).
2. `adb install -r app/build/outputs/apk/debug/app-debug.apk` (ou copier l'APK sur le téléphone et l'ouvrir).
3. Ouvrir **YA Coach**, renseigner le profil (niveau), choisir **Squat** → *Démarrer*, accepter la caméra.
4. Placer le téléphone **vertical, de profil, à hauteur de hanche, à 2,5–3 m** ; tout le corps doit être visible.
5. Après le compte à rebours, faire quelques squats : le compteur, la phase, les angles et les consignes s'affichent.
6. *Terminer* → résumé ; *Historique* pour la progression ; *Profil* pour supprimer les données.

Vérification rapide attendue : squelette affiché sur le corps, compteur qui augmente à chaque
remontée complète, message « Descends un peu plus » pour un demi-squat, « Reculez » si les pieds sortent du cadre.

## Structure

```
app/src/main/java/ma/motioncoach/ai/
  camera/        FrameAnalyzer (CameraX → bitmap droit)
  pose/          PoseDetector (MediaPipe LIVE_STREAM, GPU→CPU)
  biomechanics/  PoseModel, Geometry (angles), SideSelector
  analysis/      RepCounter, RepExerciseAnalyzer, Squat/PushUp/LungeAnalyzer, ExerciseConfigs, SessionSummary
  feedback/      FeedbackEngine, FeedbackSpeaker (TTS)
  data/          Room (entités, DAO, base), MotionRepository (sauvegarde, CSV)
  ui/            écrans Compose, navigation, thème, libellés
app/src/test/          tests unitaires (géométrie, comptage, analyseurs, feedback)
app/src/androidTest/   tests instrumentés (MediaPipe réel sur image, base Room)
app/src/sharedTest/    générateur de poses synthétiques à angles connus
```

## Limites principales

Analyse 2D monoculaire (vue de profil obligatoire, mouvements hors plan mal mesurés, pas de valgus du
genou), sensibilité aux occlusions, à la lumière et aux vêtements amples, un seul utilisateur dans le
champ, seuils non calibrés. Voir [docs/ALGORITHMS.md](docs/ALGORITHMS.md#6-limites-connues).

## Licences

Code du projet : à définir par l'auteur. MediaPipe et modèles Pose Landmarker : Apache 2.0 (Google).
