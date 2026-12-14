# MathsLabStudio

Socle applicatif ML00 du laboratoire MathsLabStudio. Les documents de référence DOC01–DOC04 sont dans le [dossier Drive du projet](https://drive.google.com/drive/folders/1uW_R_Fy36D2k1QBJCjR1CMpdrSbahaOt?usp=drive_link). L’accueil suit E01. E02–E08 et les lots LG01.x restent hors périmètre.

## Modules

- `:composeApp` : application Android, activité, manifeste, UI Compose commune et navigation MVVM/UDF.
- `:core` : contrats communs, préférences JSON versionnées et adaptateur Android de stockage local.
- `:life` : moteur, contrôleur et géométrie du Jeu de la vie.
- `:langton` : moteur, contrôleur et stockage de la Souris de Langton. Voir le [rapport LANG01](LANG01-Rapport.md) et le [format LangtonConfig V1.0](LangtonConfig-V1.0.md).

La configuration KMP et `com.android.application` sont réunies dans `:composeApp`. Les bibliothèques KMP Android utilisent le plugin Android library. La cible livrable est Android.

## Configuration

- Package : `com.studiostefan.mathslabstudio`
- Version : `1.0.0`
- Android : API 26 minimum, compile/target API 36, portrait
- Kotlin/KMP 2.2.21, Compose Multiplatform 1.9.3, Material 3 1.9.0
- AGP 8.11.1, Gradle 8.14.3, Coroutines 1.10.2, kotlinx.serialization 1.9.0
- JDK 17 pour Gradle/AGP

Les versions sont centralisées dans `gradle/libs.versions.toml` et alignées sur les plages de compatibilité publiées par Kotlin et Android.

## Construire et vérifier

Configurer `local.properties` avec le SDK Android local, puis depuis Windows :

```powershell
.\gradlew.bat :composeApp:assembleDebug
.\gradlew.bat :composeApp:assembleDebugAndroidTest
.\gradlew.bat :composeApp:connectedDebugAndroidTest
.\gradlew.bat :core:jvmTest
```

Le rapport ML00 consigne les validations réalisées. La recette sur appareil physique reste à effectuer avant le commit de clôture.
