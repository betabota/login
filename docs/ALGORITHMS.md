# Algorithmes d'analyse

> Tous les seuils ci-dessous sont des **valeurs heuristiques par défaut**, choisies à partir de
> repères de coaching courants, et **non validées scientifiquement**. Ils sont configurables
> (`ExerciseConfigs.kt`) et doivent être calibrés selon le protocole `VALIDATION_PROTOCOL.md`.
> L'application ne prétend ni détecter toutes les erreurs techniques, ni prévenir les blessures.

## 1. Chaîne de traitement par image

1. **Capture** : CameraX `ImageAnalysis` (640×480, stratégie `KEEP_ONLY_LATEST` : si l'analyse est
   plus lente que la caméra, les images intermédiaires sont abandonnées → pas de retard cumulé).
   Débit d'entrée limité à 30 img/s, image tournée à l'endroit, miroir pour la caméra frontale.
2. **Pose** : MediaPipe Pose Landmarker (BlazePose, 33 points, coordonnées normalisées + `visibility`),
   mode `LIVE_STREAM` asynchrone, délégué GPU avec repli CPU, modèle *lite* (défaut) ou *full*.
3. **Qualité** (`FrameQualityChecker`) — avant toute règle technique :
   - aucune personne → « Placez-vous dans le champ » ;
   - un point requis avec visibilité < 0,5, ou visibilité moyenne des points requis < 0,65 → « articulations non visibles » ;
   - point requis hors de l'image (marge 1 %) → « reculez » ;
   - étendue des points requis < 30 % de l'image → « rapprochez-vous ».
   Tant que la qualité est insuffisante, **aucune erreur technique n'est signalée** et le compteur
   est mis en pause ; une répétition en cours est annulée si le suivi est perdu plus de 2 s.
4. **Côté analysé** (`SideSelector`) : vue de profil ; on prend le côté gauche ou droit dont les
   points sont les plus visibles, avec une marge de 0,15 pour éviter de basculer en permanence.
5. **Angles** (`Geometry.jointAngle`) : angle ABC en degrés à partir des vecteurs BA et BC, après
   conversion en pixels (correction du rapport largeur/hauteur de l'image). Inclinaisons mesurées
   par rapport à la verticale de l'image (téléphone supposé vertical et stable).
6. **Lissage** : moyenne mobile exponentielle (α = 0,5) sur chaque métrique.
7. **Comptage** (`RepCounter`) puis **règles** et **retour** (`FeedbackEngine`).

## 2. Comptage des répétitions (machine à états)

Piloté par l'angle principal θ (genou pour squat/fente, coude pour pompe), 180° = articulation tendue.

```
IDLE --θ ≥ extended--> TOP --θ < startDescent--> DESCENT --θ remonte de 8° au-dessus du min--> ASCENT
ASCENT --θ ≥ extended--> TOP  (+1 répétition si min θ ≤ minRepAngle et durée ≥ 400 ms, sinon « partielle »)
DESCENT/ASCENT --θ ≥ extended sans profondeur suffisante--> TOP (répétition partielle)
```

- L'hystérésis (`extended` > `startDescent`) évite les doubles comptages dus au bruit autour d'un seuil.
- On part toujours de la position haute : un utilisateur qui commence accroupi n'est pas compté.
- Durées mesurées : descente (passage sous `startDescent` → minimum), remontée (minimum → retour en haut).

| Exercice | extended | startDescent | minRepAngle |
|---|---|---|---|
| Squat (genou) | 160° | 150° | 130° |
| Pompe (coude) | 150° | 140° | 120° |
| Fente (genou avant) | 155° | 145° | 125° |

## 3. Règles techniques

Une erreur « pendant le mouvement » n'est retenue que si elle persiste sur 3 images consécutives (filtrage du bruit) ;
les règles « fin de répétition » sont évaluées une fois la répétition terminée.

### Squat (vue de profil)
| Erreur | Mesure | Seuil (débutant / intermédiaire / avancé) | Consigne |
|---|---|---|---|
| Amplitude insuffisante | angle minimal du genou | > 110° / 100° / 90° | « Descends un peu plus » |
| Buste trop penché | inclinaison du tronc − inclinaison du tibia, si tronc > 35° | > 25° / 20° / 15° | « Garde la poitrine haute » |
| Descente non contrôlée | durée de descente | < 700 / 700 / 900 ms | « Descends plus lentement » |

Justification du critère tronc : en squat, un tronc à peu près parallèle au tibia est un repère de
coaching courant ; comparer le tronc au tibia plutôt qu'à un angle absolu tient compte de la
morphologie (fémurs longs → plus d'inclinaison normale). Les angles hanche et tibia sont affichés à titre informatif.

### Pompe (vue de profil)
Position de pompe exigée (tronc ≥ 50° de la verticale), sinon pas de comptage.
| Erreur | Mesure | Seuil (déb. / int. / av.) |
|---|---|---|
| Amplitude insuffisante | angle minimal du coude | > 110° / 100° / 90° |
| Bassin affaissé / trop haut | angle épaule-hanche-cheville < seuil, signe du décalage de la hanche par rapport à la ligne épaule-cheville | < 155° / 160° / 165° |
| Descente trop rapide | durée de descente | < 600 / 600 / 800 ms |

### Fente avant (vue de profil)
Genou avant = genou le plus fléchi.
| Erreur | Mesure | Seuil (déb. / int. / av.) |
|---|---|---|
| Amplitude insuffisante | angle minimal du genou avant | > 110° / 100° / 95° |
| Buste penché | inclinaison du tronc | > 30° / 25° / 20° |
| Tronc instable | variation de l'inclinaison du tronc pendant la répétition | > 20° / 15° / 12° |
| Descente trop rapide | durée de descente | < 700 ms |

## 4. Retour à l'utilisateur (`FeedbackEngine`)

- Un seul message à la fois, court et orienté action, avec la confiance de détection.
- Le même message n'est pas répété avant 3 s ; 1,2 s minimum entre deux messages différents.
- Les problèmes de cadrage doivent persister 600 ms avant d'être affichés et ne comptent pas comme corrections.
- « Bonne répétition » est affiché quand une répétition se termine sans erreur détectée.

## 5. Score technique (expérimental)

`% de répétitions comptées sans erreur détectée`. Indicateur descriptif simple, **non validé**,
affiché comme tel dans l'application. Les mesures objectives (répétitions, angles, durées) sont
présentées séparément.

## 6. Limites connues

- Analyse 2D d'une seule caméra : angles projetés, faussés si l'utilisateur n'est pas bien de profil
  (mouvement hors plan, rotation du bassin). Le valgus du genou n'est **pas** évalué (nécessite une vue de face).
- Occlusions (membre caché par l'autre, vêtements amples, objets) → points peu fiables ; l'application
  les signale mais ne peut pas toujours les détecter.
- Inclinaisons calculées par rapport à la verticale de l'image : le téléphone doit être vertical.
- Précision de MediaPipe variable selon la lumière, la distance, la morphologie et la tenue.
- Un seul utilisateur dans le champ (`numPoses = 1`).
