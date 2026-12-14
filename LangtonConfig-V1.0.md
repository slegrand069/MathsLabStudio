# Format d’échange LangtonConfig V1.0

Extension `.langton.json`. Le document est un objet JSON en UTF-8. L’import accepte un BOM UTF-8 facultatif. Le type MIME utilisé par l’export Android est `application/json`.

## Structure et validation

| Objet | Propriété | Règle |
| --- | --- | --- |
| Racine | `format` | Chaîne exacte `MathsLabStudio.LangtonConfig`. |
| Racine | `version` | Chaîne exacte `1.0`. Une autre version provoque le rejet du fichier entier. |
| Racine | `configurations` | Tableau de 1 à 500 configurations, dans l’ordre d’importation. |
| Configuration | `name` | Chaîne obligatoire, de 1 à 100 unités UTF-16 après suppression des espaces aux extrémités. Un nom composé uniquement d’espaces est invalide. |
| Configuration | `description` | Chaîne facultative de 1 000 unités UTF-16 au maximum. L’absence de la propriété équivaut à une chaîne vide. |
| Configuration | `cells` | Tableau obligatoire des cases actives, éventuellement vide. Une paire `(x, y)` y figure au plus une fois. Toute autre case est blanche. Les cases importées sont sans auteur. |
| Configuration | `ants` | Tableau obligatoire de 1 à 10 souris. L’ordre du tableau détermine l’ordre d’exécution. Les couleurs doivent être distinctes après conversion des anciens identifiants. Plusieurs souris peuvent occuper la même case. |
| Case et souris | `x` et `y` | Entiers JSON signés entre −2 147 483 648 et 2 147 483 647 inclus. Les chaînes, décimaux et notations exponentielles sont invalides. X croît à droite, Y vers le bas. |
| Souris | `direction` | Chaîne sensible à la casse. Valeurs autorisées `N`, `E`, `S` et `W`. |
| Souris | `color` | Identifiant sensible à la casse, défini par la palette ci-dessous. |

La taille maximale d’un document est de 6 Mio (6 291 456 octets), avec 65 536 cases actives par configuration et 100 000 au total. Ces limites s’appliquent également à la bibliothèque personnelle pour qu’elle reste exportable en un fichier. Le format rejette les propriétés inconnues et les valeurs `null`. Chaque clé d’un objet doit être émise une seule fois. À la lecture, le parseur JSON retient la dernière valeur lorsque la même clé figure plusieurs fois.

L’import ajoute l’ensemble du fichier en une seule opération. Une configuration invalide fait rejeter le document entier avec un message indiquant son rang lorsque l’erreur se trouve dans une entrée. La comparaison des noms ignore la casse. Une collision avec la bibliothèque ou avec une entrée précédente du fichier ajoute le premier suffixe libre ` (2)`, ` (3)`, etc. La fin du nom peut être raccourcie pour respecter sa longueur maximale. Les entrées existantes conservent leur contenu.

L’export contient toutes les configurations personnelles. La sélection des fichiers et destinations passe par le sélecteur Android. Le JSON d’échange représente des configurations initiales et omet les favoris, les cases attribuées, l’état en cours et l’historique de simulation.

## Palette depuis LANG01.8

| Ordre | Identifiant | Couleur | Hexadécimal |
| ---: | --- | --- | --- |
| 1 | `BLACK` | Noir | `#000000` |
| 2 | `RED` | Rouge | `#EF4444` |
| 3 | `BLUE_DARK` | Bleu foncé | `#1D4ED8` |
| 4 | `GREEN_DARK` | Vert foncé | `#15803D` |
| 5 | `YELLOW` | Jaune | `#EAB308` |
| 6 | `PURPLE` | Violet | `#9333EA` |
| 7 | `ORANGE` | Orange | `#F97316` |
| 8 | `BLUE_LIGHT` | Bleu clair | `#38BDF8` |
| 9 | `BROWN` | Marron | `#795548` |
| 10 | `GREEN_LIGHT` | Vert clair | `#84CC16` |

La structure et la version `1.0` du fichier sont conservées. À la lecture, `PINK` devient `GREEN_LIGHT` et `GREEN` devient `GREEN_DARK`. Les huit autres identifiants gardent leur signification. L’ordre des souris est conservé. Un ancien fichier valide garde ainsi des couleurs distinctes. Dans un fichier mélangeant les deux palettes, une configuration qui contient à la fois un ancien identifiant et son équivalent actuel provoque le rejet de l’import entier.

Les nouveaux exports écrivent les identifiants de la palette actuelle. Un lecteur antérieur à LANG01.8 peut rejeter un export qui contient `GREEN_DARK` ou `GREEN_LIGHT`.

## Exemple valide

```json
{
  "format": "MathsLabStudio.LangtonConfig",
  "version": "1.0",
  "configurations": [
    {
      "name": "Langton classique",
      "description": "Configuration historique",
      "cells": [],
      "ants": [
        {"x": 0, "y": 0, "direction": "N", "color": "BLACK"}
      ]
    },
    {
      "name": "Duel sur îlot noir",
      "cells": [
        {"x": 0, "y": 0},
        {"x": 0, "y": 1},
        {"x": 1, "y": 0},
        {"x": 1, "y": 1}
      ],
      "ants": [
        {"x": -2, "y": 0, "direction": "E", "color": "RED"},
        {"x": 3, "y": 0, "direction": "W", "color": "BLUE_DARK"}
      ]
    }
  ]
}
```

## Exemples invalides

Ce document est un JSON syntaxiquement valide. Il est rejeté car sa seconde configuration contient deux souris de la même couleur, même si sa première configuration est correcte.

```json
{
  "format": "MathsLabStudio.LangtonConfig",
  "version": "1.0",
  "configurations": [
    {"name": "Classique", "cells": [], "ants": [{"x": 0, "y": 0, "direction": "N", "color": "BLACK"}]},
    {
      "name": "Duel",
      "cells": [],
      "ants": [
        {"x": -1, "y": 0, "direction": "E", "color": "RED"},
        {"x": 1, "y": 0, "direction": "W", "color": "RED"}
      ]
    }
  ]
}
```

Les modifications suivantes de l’exemple valide provoquent également un rejet.

| Modification | Motif |
| --- | --- |
| `"version": "2.0"` | Version non prise en charge. |
| `"name": "   "` | Nom vide après nettoyage. |
| `"direction": "NE"` ou `"color": "BLUE"` | Valeur hors de la liste autorisée. |
| `"x": "1"`, `"x": 1.0` ou `"x": 2147483648` | Coordonnée de type ou de valeur invalide. |
| `"ants": []` | Aucune souris active. |
| Une souris en `PINK` et une autre en `GREEN_LIGHT` | Couleur répétée après conversion dans la même configuration. |
| `"cells": [{"x": 0, "y": 0}, {"x": 0, "y": 0}]` | Case active répétée. |
| Accolade de fermeture manquante | JSON malformé. |
