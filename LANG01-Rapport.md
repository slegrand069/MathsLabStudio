# LANG01 — Souris de Langton

## Analyse du dépôt avant modification

Le dépôt de référence est `C:\DEV\StudioStefan\MathsLabStudio`. Il était propre sur `main` au commit `9f17f6a`, aligné avec `origin/main`. La copie de travail présente dans l’espace Codex contenait des changements locaux du Jeu de la vie. Le lot part du commit du dépôt de référence.

L’inventaire automatisé `inventory.py` 1.0.0, schéma 1.0, a terminé avec le statut `ok` et le code 0. Il a recensé 74 fichiers totalisant 45 945 429 octets, dont 44 fichiers Kotlin, 5 scripts Gradle Kotlin et 6 documents Markdown. Il a exclu les répertoires techniques Git, Gradle, IDE et de compilation. Aucun lien n’a été exclu.

L’analyse sémantique a couvert la navigation et l’assemblage Android, l’écran et les commandes de Life, la caméra, l’encodage des coordonnées, le générateur aléatoire, les dépôts de préférences et de favoris ainsi que les tests correspondants. Les binaires, les images de recette et les métadonnées IDE ont servi uniquement à l’inventaire. Aucun composant de graphique réutilisable n’était présent dans ce commit.

## Intégration

- `:langton` contient le moteur, le contrôleur, les dix préréglages et le contrat d’échange en Kotlin commun. Le module réutilise la caméra, les coordonnées signées compactées et SplitMix64 de `:life`. Les fichiers Android du module adaptent le stockage privé.
- `:composeApp` ajoute une destination et des écrans Material 3. Le rendu Canvas utilise la même projection que Life avec une grille blanche et des flèches à contour contrasté. Le déplacement à un doigt, le pincement et les boutons de zoom déplacent uniquement la caméra.
- Le stockage reprend le principe des fichiers temporaires synchronisés et renommés du dépôt Android existant. Les formats internes de Life et de Langton sont indépendants.
- La navigation est le seul point commun modifié côté interface. Le moteur, le contrôleur, l’écran et les dépôts du Jeu de la vie conservent leurs implémentations.

## Comportements et comptage

| Indicateur | Convention |
| --- | --- |
| Itérations globales | Une par tour complet des souris actives dans leur ordre de création. Le pas-à-pas exécute un tour. |
| Déplacements individuels | Un par souris ayant terminé son déplacement. Les déplacements manuels ne l’incrémentent pas. |
| Cases actives | Toute case actuellement active, avec ou sans auteur. Éditer une case active la désactive et retire son attribution. |
| Cases distinctes visitées | Union des positions des souris lors d’un chargement ou d’une réinitialisation et des départs et arrivées des déplacements simulés. Les placements manuels ne comptent que lorsque la souris effectue un déplacement à partir de la nouvelle case ou qu’elle y arrive par simulation. Les cases actives initiales sans passage d’une souris ne comptent pas. |
| Zone explorée | Rectangle englobant les cases visitées, bornes incluses. Largeur et hauteur utilisent des entiers 64 bits. |
| Vitesse réelle | Différence des itérations sur le temps monotone écoulé entre deux relevés, en itérations par seconde. La valeur est de zéro en pause. |
| Virages et actions individuelles | Chaque virage à droite correspond à une activation, chaque virage à gauche à une désactivation. L’activation crédite l’auteur, tandis qu’une désactivation retire une attribution à l’auteur précédent. |

Les identifiants des souris restent stables jusqu’à la réinitialisation ou au chargement d’une nouvelle expérience. Supprimer une souris conserve son historique, son identifiant et la couleur de ses cases actives. Une nouvelle souris prend la première couleur disponible dans la palette, avec son propre identifiant.

Les modifications faites à l’itération zéro définissent la configuration initiale réutilisable. Après le premier tour, seuls l’état courant et les compteurs correspondants évoluent. « Configuration initiale » reprend les cellules, les souris et leur ordre exacts, y compris si l’expérience a commencé par un tirage aléatoire. « Réinitialisation totale » charge Langton classique. Les deux commandes repartent avec les statistiques du nouvel état initial.

Le remplissage aléatoire utilise un rectangle centré sur l’origine, de 1 à 256 cases par côté, avec une densité de 0 à 100 % et une graine signée facultative. Le placement aléatoire d’une souris utilise un carré de 21 × 21 cases centré sur la case au milieu de l’écran. Les positions peuvent coïncider.

## Affichage et simulation longue

Le quadrillage automatique et l’édition des cases commencent à 8 px par case. En mode « Toujours visible », les lignes se regroupent par puissances de deux sous 4 px par case. Les flèches sont masquées sous 14 px par case ou lorsque des souris cohabitent et disposent de moins de 7 px chacune. La caméra est conservée au chargement d’une configuration et lors des réinitialisations. Le viseur « Recentrer la grille » place l’origine `(0, 0)` au centre de la vue en conservant le zoom. Il est disponible en pause et en lecture.

Le moteur sérialise les actions dans un seul contrôleur. En rythme normal, la consigne est de 1 à 240 itérations/s. TURBO calcule par tranches d’environ 5 ms, avec une nouvelle consultation des commandes entre les tranches. La grille rend les seules cases du champ visible environ toutes les 40 ms. Les compteurs et les courbes sont publiés à environ 200 et 500 ms, avec mise à jour immédiate à la pause. L’historique conserve le point initial, échantillonne à intervalles croissants en doublant le pas lorsqu’il atteint 1 024 points, et affiche en plus la valeur courante si nécessaire.

La grille creuse indexe les cases actives par blocs de 32 × 32. Le budget estimé du moteur représente un tiers du tas disponible et inclut les cases actives, les visites, la configuration initiale et l’historique des souris. Le contrôleur vérifie également la pression mémoire signalée par Android. Un dépassement de budget ou de coordonnées suspend la simulation et affiche le motif. Les itérations, déplacements et identifiants utilisent des entiers signés de 64 bits. Chaque tour vérifie les destinations avant toute mutation, pour que le franchissement des bornes d’une coordonnée 32 bits conserve un état cohérent.

## Continuité de session

`langton-session.gz` contient un instantané binaire versionné et compressé en flux. Il enregistre les cellules avec leur auteur, la grille initiale, les souris actives et supprimées, leurs compteurs, les visites, l’historique échantillonné, la caméra, le quadrillage, le mode d’affichage, la vitesse et TURBO. La vitesse mesurée reprend à zéro au chargement.

Le contrôleur enregistre environ toutes les 15 secondes en lecture, vers 600 ms après une première modification en pause, ainsi qu’à la pause, à la sortie de l’écran et lors de la mise en arrière-plan Android. Le moteur suspend brièvement ses pas pendant l’enregistrement sur le thread d’E/S, afin que l’instantané corresponde à une itération complète. Le fichier temporaire est synchronisé avant son renommage atomique. Un échec conserve le dernier fichier complet et affiche une erreur.

Après destruction du processus, ouvrir « Souris de Langton » retrouve la dernière session effectivement persistée, en pause. Un arrêt brutal peut perdre les itérations depuis le dernier enregistrement terminé. L’intervalle habituel est d’environ 15 secondes en lecture. Une écriture longue ou indisponible peut étendre cet intervalle.

Les configurations personnelles sont stockées dans un fichier distinct remplacé atomiquement. Une importation publie le nouveau contenu uniquement après validation complète et écriture réussie. Les règles et exemples du format ouvert figurent dans [LangtonConfig V1.0](LangtonConfig-V1.0.md).

## Qualification initiale de LANG01

La compilation des APK de débogage et d’instrumentation a réussi. Les suites JVM couvrent 12 tests Langton, 31 tests du Jeu de la vie et 5 tests de `:core`. L’émulateur Pixel 8 Pro sous Android 17 a exécuté 9 tests instrumentés. La recette vérifie notamment le rendu du quadrillage et des flèches à plusieurs niveaux de zoom, la bascule couleur en lecture, les commandes, l’édition, la navigation et la reprise en pause. Les tests de stockage exercent la restauration du point de contrôle, le rejet d’un import invalide et l’export puis réimport.

```powershell
.\gradlew.bat :langton:jvmTest :life:jvmTest :core:jvmTest
.\gradlew.bat :composeApp:assembleDebug :composeApp:assembleDebugAndroidTest
.\gradlew.bat :composeApp:connectedDebugAndroidTest
```

Le test de référence compare 10 832 déplacements classiques à un automate indépendant à coordonnées cartésiennes. Après l’itération 10 400, il vérifie pour chaque phase répétée que l’orientation revient au même état après 104 déplacements, que la position est translatée du même vecteur diagonal de composantes absolues 2 et que le nombre de cases actives augmente de 12. La période et la dérive diagonale concordent avec les résultats publiés. [How Long Can The Escaping Ant Be Confined?](https://drops.dagstuhl.de/storage/00lipics/lipics-vol386-mfcs2026/html/LIPIcs.MFCS.2026.49/LIPIcs.MFCS.2026.49.html)

## LANG01.8 — Palette et recentrage

La [palette fixe](LangtonConfig-V1.0.md#palette-depuis-lang018) s’applique aux nouvelles souris, aux préréglages, au rendu et aux graphiques. La lecture des configurations et des sessions convertit `PINK` en `GREEN_LIGHT` et `GREEN` en `GREEN_DARK`. Les anciennes sessions conservent les identifiants de souris, leur ordre, les attributions et les statistiques, y compris pour les souris supprimées. Les sauvegardes suivantes et les exports utilisent les identifiants actuels. Les fichiers réécrits avec les nouveaux verts peuvent être rejetés par les versions antérieures à LANG01.8.

Le viseur est au milieu de la barre d’action, entre la réinitialisation et le zoom. Il réutilise le recentrage de la caméra du Jeu de la vie et agit uniquement sur la position de la vue.

Les APK de débogage et d’instrumentation ont été compilés. Les 15 tests JVM de Langton et les 10 tests instrumentés sur Pixel 8 Pro sous Android 17 ont réussi. Ils couvrent l’ordre et les valeurs des dix couleurs, les échanges JSON, la restauration d’une ancienne session, le rendu des quatre premières couleurs à 6,5 px par case, le recentrage avec conservation du zoom en pause et en lecture, et l’absence de recentrage au chargement. Le test de l’autoroute de période 104 fait partie de la suite JVM. La validation sur téléphone physique communiquée par Stefan portait sur LANG01 avant ces ajustements.

Les 31 tests JVM du Jeu de la vie et les 5 tests JVM de `:core` ont également été relancés avec succès.
