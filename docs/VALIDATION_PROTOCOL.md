# Protocole de validation (pour le mémoire)

> Aucun résultat scientifique n'est fourni ici : ce document décrit **comment** les obtenir.
> Les tests automatisés du dépôt vérifient le code (calculs, logique), pas la validité biomécanique.

## 1. Questions de recherche

1. Le comptage automatique des répétitions est-il en accord avec un comptage humain ?
2. Les erreurs détectées (amplitude, inclinaison du tronc, vitesse) correspondent-elles à l'évaluation d'un coach qualifié ?
3. Les angles mesurés en 2D sont-ils proches d'une mesure de référence (goniomètre / logiciel d'analyse vidéo type Kinovea) ?
4. La latence caméra → retour est-elle compatible avec un retour « temps réel » (< ~200 ms visé) ?
5. La robustesse est-elle suffisante selon la lumière, la distance, l'orientation, la morphologie et le niveau ?

## 2. Participants et éthique

- Recrutement : N participants adultes volontaires (viser ≥ 15–20, niveaux débutant à avancé, morphologies variées).
- **Consentement éclairé écrit** avant toute séance (objectif, données collectées, droit de retrait).
- Critères d'exclusion : douleur ou blessure en cours, contre-indication médicale.
- L'application n'enregistre aucune vidéo. Si une vidéo de référence est nécessaire pour le coach / Kinovea,
  elle est filmée séparément avec consentement explicite, stockée chiffrée, anonymisée, et supprimée à la fin de l'étude.
- Données exportées (CSV) pseudonymisées (identifiant participant, pas de nom).

## 3. Matériel et installation

- Smartphone Android (noter modèle, version Android, délégué GPU/CPU et modèle lite/full affichés dans le résumé).
- Trépied, téléphone vertical, à hauteur de hanche, **de profil**, 2,5–3 m ; tout le corps visible.
- Caméra de référence (optionnelle) filmant simultanément pour l'évaluation par le coach.

## 4. Conditions expérimentales

| Facteur | Modalités |
|---|---|
| Lumière | intérieure normale, faible, contre-jour |
| Distance | 2 m, 3 m, 4 m |
| Orientation | profil strict (90°), 45°, face |
| Exercice | squat (prioritaire), pompe, fente |
| Exécution | correcte ; erreurs volontaires scriptées (squat partiel, buste penché, descente rapide) |

Pour chaque condition : 1 série de 10 répétitions. Erreurs scriptées : le participant reçoit une consigne
(« descends seulement à mi-hauteur sur les répétitions 3, 6, 9 ») pour disposer d'une vérité terrain.

## 5. Recueil

- Application : résumé de séance + **export CSV** (bouton « Partager CSV ») : angle minimal, durées,
  inclinaison maximale du tronc et erreurs **par répétition** ; latence moyenne, FPS, confiance.
- Observateur humain : comptage indépendant des répétitions.
- Coach qualifié : pour chaque répétition (à partir de la vidéo de référence), présence/absence de chaque erreur.
- Référence angulaire : angle du genou au point bas mesuré dans Kinovea sur la vidéo de référence.

## 6. Indicateurs

| Question | Indicateur |
|---|---|
| Comptage | erreur absolue moyenne (MAE) par série, % de séries exactes, Bland–Altman |
| Détection d'erreurs (par répétition, par type) | matrice de confusion, précision, rappel, F1 ; κ de Cohen app/coach |
| Angles | MAE et biais (°) app vs Kinovea, corrélation intraclasse (ICC) |
| Latence | médiane et 95e percentile de la latence affichée ; mesure externe optionnelle (caméra haute vitesse filmant l'écran et le sujet) |
| Robustesse | indicateurs ci-dessus par condition ; % de temps avec alerte de cadrage |

Note sur la latence : la latence affichée par l'application mesure le temps entre l'entrée de l'image
dans l'analyse et la fin de l'inférence ; elle n'inclut pas l'exposition du capteur ni l'affichage.

## 7. Calibration des seuils

Utiliser une partie des données (ex. 1/3 des participants) pour ajuster les seuils de `ExerciseConfigs.kt`
(courbes ROC par erreur), puis évaluer sur les participants restants pour éviter le sur-ajustement.
Rapporter les seuils finaux et justifier les écarts aux valeurs par défaut.

## 8. Analyse et limites à discuter

- Analyse séparée par exercice, condition et niveau.
- Discuter : projection 2D, mouvements hors plan, occlusions, taille d'échantillon, variabilité
  inter-évaluateurs, généralisation à d'autres téléphones.
