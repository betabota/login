# Rapport de tests (résultats réellement exécutés)

Environnement : VM Linux x86_64 (2 cœurs, 8 Go), JDK 17, Gradle 8.11.1, AGP 8.7.3, Android SDK 35.
Émulateur : Pixel 6, Android 15 (API 35, image Google APIs x86_64), rendu logiciel (SwiftShader),
caméra émulée, bibliothèques natives MediaPipe ARM exécutées via la couche de traduction ARM de l'émulateur.
**Aucun test n'a été fait sur un vrai téléphone ni avec une vraie personne devant la caméra.**

## 1. Compilation

| Commande | Résultat |
|---|---|
| `./gradlew :app:assembleDebug` | OK — `app-debug.apk` (~59 Mo, ARM uniquement : arm64-v8a, armeabi-v7a) |
| `./gradlew :app:assembleDebugAndroidTest` | OK |
| `./gradlew :app:assembleRelease` (v1.0.0, `ma.yacoach.app`) | OK — `app-release.apk` (~52 Mo), signature vérifiée avec `apksigner verify` (certificat « CN=Youssef Allouani, OU=YA Coach, C=MA ») |

## 2. Tests unitaires JVM — `./gradlew :app:testDebugUnitTest`

**34 tests, 0 échec.**

| Classe | Tests | Ce qui est vérifié |
|---|---|---|
| `GeometryTest` | 8 | angle articulaire (90°, 180°, 45°, cas dégénéré), correction du rapport d'image, inclinaison, signe du décalage hanche/ligne, filtre EMA |
| `RepCounterTest` | 8 | 10 répétitions propres = 10 ; pas de double comptage avec bruit ±4° ; oscillations en position haute ignorées ; mouvements partiels non comptés ; départ accroupi non compté ; mesure des durées ; répétition trop rapide rejetée ; réinitialisation |
| `AnalyzerTest` | 14 | angles corrects sur poses synthétiques ; squats corrects sans erreur ; squat partiel, descente rapide, buste trop penché détectés ; tronc parallèle au tibia non signalé ; effet du niveau sur la profondeur cible ; visibilité faible → pas de comptage + message ; personne absente ; hors cadre ; pompes : comptage, bassin affaissé, bassin haut, mouvement de bras debout non compté ; résumé de séance |
| `FeedbackEngineTest` | 4 | anti-répétition (3 s), écart minimal entre messages, persistance des problèmes de cadrage, problème intermittent ignoré |

Limite : ces tests utilisent des poses **synthétiques** (angles connus). Ils valident la logique et les
calculs, pas la précision de MediaPipe ni la pertinence biomécanique des seuils.

## 3. Tests instrumentés sur émulateur — `am instrument` (équivalent `connectedDebugAndroidTest`)

**4 tests, 0 échec.**

| Test | Résultat observé |
|---|---|
| `PoseDetectorInstrumentedTest.detectsPersonAndComputesPlausibleAngles` | MediaPipe (modèle lite, CPU) détecte la personne sur une photo publique de posture de fente (`pose.jpg`, MediaPipe) : 33 points ; genou gauche 174,4°, genou droit 102,1° (cohérent visuellement : jambe arrière tendue, jambe avant fléchie) ; l'analyseur de fente retient bien le genou avant |
| `PoseDetectorInstrumentedTest.fullModelAlsoDetects` | modèle full : personne détectée |
| `PoseDetectorInstrumentedTest.noPersonDeliversEmptyResultPromptly` | image sans personne : résultat « aucune personne » renvoyé pour chaque image |
| `DatabaseInstrumentedTest.saveCompareExportAndDelete` | sauvegarde de 2 séances + répétitions, comparaison avec la séance précédente, export CSV, suppression en cascade, suppression totale |

Temps d'inférence mesurés **sur l'émulateur** (non représentatifs d'un téléphone : CPU virtualisé + traduction ARM) :
lite ≈ 740–1 390 ms/image, full ≈ 1 330–2 150 ms/image.

## 4. Vérification manuelle de l'application sur émulateur

| Étape | Résultat |
|---|---|
| Lancement, écran d'accueil en français | OK (capture `01_home.png`) |
| « Démarrer l'analyse » → permission caméra → compte à rebours → aperçu caméra | OK, aperçu de la caméra émulée affiché (`02_session.png`) |
| Aucune personne devant la caméra | message « Personne détectée : aucune — Place-toi dans le champ de la caméra. », compteur à 0, confiance 0 % |
| « Terminer » → résumé de séance enregistré | OK (`03_summary.png`) : 0 répétition, mesures « — », « Première séance pour cet exercice », latence affichée |
| Onglets Exercices / Historique / Profil | OK : 3 exercices listés, la séance enregistrée apparaît dans l'historique, réglages et suppression des données affichés (`04_library.png`, `05_history.png`, `06_profile.png`) |
| Latence capture → analyse affichée sur émulateur | ≈ 6–10 s : **non représentative** (émulateur très lent, rendu logiciel) ; à mesurer sur téléphone |

**Non vérifié** : comptage et consignes en conditions réelles (personne qui fait des squats devant une vraie
caméra), délégué GPU, performances sur téléphone, synthèse vocale audible, écrans Historique/Profil avec données réelles.

### APK release 1.0.0 sur émulateur

Installation de l'APK release signé : l'application s'appelle « YA Coach » avec l'icône « YA » dans le lanceur,
la bibliothèque MediaPipe se charge, une séance démarre (aperçu caméra, « En attente de la position de départ »)
et le résumé s'enregistre. La section « À propos » (auteur, version, cadre du mémoire) s'affiche dans Profil.

## 5. Problèmes trouvés et corrigés pendant les tests

1. **MediaPipe ne fournit pas de bibliothèque native x86_64** (0.10.26.1) → plantage `UnsatisfiedLinkError`
   sur émulateur x86_64 détecté par le test instrumenté. Correction : APK limité aux ABI ARM (`abiFilters`),
   message d'erreur explicite si l'initialisation échoue.
2. **Risque d'accumulation de latence** si l'inférence est plus lente que la caméra : une seule image est
   désormais traitée à la fois, les images reçues pendant l'inférence sont ignorées avant toute conversion.
3. Une valeur attendue erronée dans un test de géométrie (rapport d'image) a été corrigée (le code était juste).

## 6. Pour reproduire

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest   # téléphone ARM ou émulateur API 30+ branché
```
