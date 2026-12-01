# MathsLabStudio — Rapport du lot ML00

**État : lot ML00 validé par l’utilisateur.** La validation comprend explicitement la conformité graphique de l’accueil E01. DOC01–DOC04 ont été consultés avant les corrections. Le projet déclare exactement les trois modules prescrits par DOC02. Les validations manuelles sur appareil physique ci-dessous restent non exécutées.

Date : 1 décembre 2026. Lot réalisé : ML00 uniquement.

![Accueil E01 capturé sur l’émulateur](artifacts/ML00-emulator-home.png)

## Synthèse des réalisations

- Projet Kotlin Multiplatform et Compose Multiplatform initialisé en Gradle Kotlin DSL, Android API 26 minimum, application 1.0.0, identifiant `com.studiostefan.mathslabstudio`.
- Modules strictement limités à `:composeApp`, `:core` et `:life`.
- Accueil E01 : fond noir, atome menthe, nom et sous-titre centrés, cartes Jeu de la vie et Paramètres, version `V1.0.0`.
- Navigation MVVM/UDF pilotée par un seul état `StateFlow`, Retour système et bouton Retour.
- Préférences JSON versionnées dans le code commun et stockage privé Android dans `preferences.json`.
- Aucun moteur, Canvas ou outil de simulation, favori, statistique, import/export ou fonction LG01.x n’a été développé.

## Référentiel lu

- [DOC01 — Cadrage fonctionnel V1.0](https://docs.google.com/document/d/1jFhqvIGjwXJf0FH6N77aD_fuOZNS5fom/edit)
- [DOC02 — Architecture et découpage technique V1.0](https://docs.google.com/document/d/1pD-k_ai_LcB9inCoNomouXnxgLy5uG2S/edit)
- [DOC03 — Cahier de recette V1.0](https://docs.google.com/document/d/1JmTQSA3x9amJQsCdR0oBqHf1fblx9OaY/edit)
- [DOC04 — Planche graphique E01–E08](https://drive.google.com/file/d/1FYK3uBlTlR4PhA8DTPL6JGK_MAOY6eH8/view)

E01 est appliqué à ML00. Les maquettes E02–E08 décrivent les lots ultérieurs et ne sont pas implémentées. Les transparences de panneaux de simulation restent des références futures et n’ajoutent aucun élément à l’accueil.

## Architecture et arborescence

```text
MathsLabStudio/
├── composeApp/
│   └── src/
│       ├── commonMain/                 # UI Compose, thème et ViewModel de navigation
│       ├── androidMain/                # MainActivity et manifeste Android
│       └── androidInstrumentedTest/    # Tests de navigation et stockage local
├── core/
│   ├── src/commonMain/                 # PreferenceStore, dépôt et codec JSON versionné
│   ├── src/commonTest/                 # Tests du codec JSON
│   ├── src/jvmTest/                    # Tests du dépôt de préférences
│   └── src/androidMain/                # Adaptateur de stockage privé Android
├── life/                               # Module KMP réservé au futur moteur/contrôleur
├── gradle/                             # Wrapper et catalogue des versions
├── artifacts/                          # APK Debug et preuves de test émulateur
└── ML00-Rapport.md
```

`core/commonMain` n’importe aucune API Android. L’adaptateur Android est dans `core/androidMain`; il remplit la frontière `PreferenceStore`. `life` ne contient pas encore de code métier. Aucune cible d’application Windows n’est déclarée.

## Versions des dépendances

| Composant | Version/configuration |
|---|---:|
| Kotlin / Kotlin Multiplatform | 2.2.21 |
| Compose Multiplatform | 1.9.3 |
| Compose Material 3 | 1.9.0 |
| Android Gradle Plugin | 8.11.1 |
| Gradle Wrapper | 8.14.3 |
| Coroutines / StateFlow | 1.10.2 |
| kotlinx.serialization JSON | 1.9.0 |
| Activity Compose | 1.11.0 |
| AndroidX Test Runner / JUnit | 1.6.2 / 1.2.1 |
| JDK de validation | Eclipse Temurin 17.0.21+1 |
| Android min / compile / target | API 26 / 36 / 36 |

Les versions sont centralisées dans `gradle/libs.versions.toml`. Kotlin 2.2.21 prend en charge Gradle 7.6.3–8.14 et AGP 7.3.1–8.11.1 ; AGP 8.11 requiert Gradle 8.13 et JDK 17, et prend en charge API 36 ([compatibilité KMP](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html), [notes AGP 8.11](https://developer.android.com/build/releases/agp-8-11-0-release-notes), [compatibilité Compose Multiplatform](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html)).

## Décisions techniques

- Le plugin `com.android.application` et le plugin Kotlin Multiplatform cohabitent dans `:composeApp`, avec `androidTarget()` et les versions antérieures à AGP 9, afin de respecter le découpage exact de DOC02.
- `:core` et `:life` sont des bibliothèques KMP Android/JVM. Aucun target Windows n’est livré.
- Palette E01 : noir `#000000`, menthe `#66E0A3`, surface `#1F1F1F`, texte `#D0D0D0`.
- Les cartes du menu font 72 dp de haut, le bouton Retour 48 dp. Le manifeste verrouille l’activité en portrait.
- La navigation détient une unique pile d’écrans dans `AppNavigationViewModel.state`; les actions UI modifient cet état et Compose l’observe.
- Le codec encode `{ "schemaVersion": 1, "data": ... }` et rejette les versions non prises en charge. La migration de schéma reste hors ML00.
- Le stockage Android écrit un temporaire synchronisé puis le renomme vers `preferences.json`. Les fichiers de session A/B et la reprise de simulation sont hors périmètre ML00.

## Compilation et APK

Commande exécutée avec JDK 17 :

```powershell
.\gradlew.bat --no-daemon --console=plain :composeApp:assembleDebug :composeApp:assembleDebugAndroidTest :composeApp:assembleDebugUnitTest :core:jvmTest :life:jvmTest
```

Résultat : **BUILD SUCCESSFUL**. Les trois modules compilent. `:life:jvmTest` ne contient pas de test (`NO-SOURCE`) car aucune logique métier n’est introduite. L’APK Debug et l’APK de tests instrumentés ont été générés puis installés sur `emulator-5554` (Android API 37).

APK Debug généré et conservé dans le dossier cible (artefact de build local exclu de Git) : `C:\DEV\StudioStefan\MathsLabStudio\artifacts\MathsLabStudio-1.0.0-debug.apk`.

## Résultats détaillés des vérifications

| Vérification | Résultat réellement observé | Preuve / limite |
|---|---|---|
| Compilation Android et des modules | Réussie | commande Gradle ci-dessus |
| Génération APK Debug | Réussie | `aapt`: package, version, minSdk 26, targetSdk 36 confirmés |
| Génération APK de tests | Réussie | `:composeApp:assembleDebugAndroidTest` |
| Tests JVM `core` | 3 réussis, 0 échec | 2 tests codec JSON et 1 test dépôt/rechargement |
| Tests instrumentés Android | **2 réussis** | navigation et lecture/écriture du fichier JSON ; `OK (2 tests)` |
| Lancement Android | Réussi | Pixel 8 Pro virtuel, API 37 |
| Menu E01 / deux entrées / version | Vérifié | capture et hiérarchie UI ; aucune troisième entrée |
| Navigation Jeu de la vie et Paramètres | Réussie | ouverture des deux écrans provisoires, Retour système vers l’accueil |
| Préférences locales JSON | Réussi | fichier privé `files/preferences.json` créé et relu |
| Orientation portrait | Réussie sur émulateur | après demande de rotation paysage : `SCREEN_ORIENTATION_PORTRAIT`, fenêtre en `ROTATION_0` |
| Indépendance Android du code commun | Conforme à l’inspection | aucun import Android dans `core/commonMain`; `life` sans source métier |
| Recette physique | Non exécutée | aucun essai sur appareil physique n’est déclaré comme réussi |

## Difficultés rencontrées

- Le premier essai sous JBR 25 a échoué avant configuration Gradle 8.14.3 (`IllegalArgumentException: 25.0.2` dans Kotlin DSL). Un JDK 17 Eclipse Temurin a été téléchargé dans `.tooling/` du workspace, exclu de Git, puis la compilation complète a réussi.
- Android Studio a signalé un décalage de version XML entre ses outils et les métadonnées SDK, sans échec de build. AGP a installé Build Tools 35 requis par sa configuration ; `libandroidx.graphics.path.so` n’a pas été stripée et a été empaquetée telle quelle.
- Les dimensions E01 doivent encore être validées sur appareil physique, conformément au document de référence.

## Procédure de recette manuelle sur appareil physique

Le lot a été validé par l’utilisateur, notamment pour l’apparence de l’accueil. Les contrôles ci-dessous n’ont pas été réalisés sur appareil physique; ils restent une procédure de vérification possible et ne sont pas déclarés exécutés.

1. Installer l’APK ci-dessus sur un appareil Android API 26 ou supérieure, puis lancer MathsLabStudio.
2. Vérifier l’écran E01 : fond noir, atome menthe, titre, sous-titre, deux entrées seulement et `V1.0.0`.
3. Ouvrir « Jeu de la vie », vérifier « Écran provisoire », puis revenir avec la flèche et le Retour système.
4. Ouvrir « Paramètres », vérifier l’écran provisoire et revenir à l’accueil.
5. Tenter une rotation paysage : l’application doit rester en portrait.
6. Vérifier lisibilité, zones tactiles, marges et absence de chevauchement sur l’appareil.
7. Consigner séparément tout résultat physique si cette recette est menée ultérieurement.

## Git

Le dépôt Git local utilise la branche `main` et le remote `origin` vers `https://github.com/slegrand069/MathsLabStudio`. Message de clôture prévu : `feat(ML00): initialize MathsLabStudio application foundation`.
