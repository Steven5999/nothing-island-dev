# Kit PC (zip) : uniquement les outils de build

Le code de l'app est sur GitHub. Le zip ne contient **aucun fichier de l'app** (pas de `app/`, `src/`, `res/`, `.kt`).

Contenu attendu du zip :
- `jdk17/`        : JDK 17
- `android-sdk/`  : SDK Android (platform 35, build-tools, platform-tools)
- `gh/`           : GitHub CLI (`gh auth login` une fois)
- `keystore.jks` + `keystore.properties` : signature (privés, jamais sur GitHub)
- optionnel : cache Gradle (`.gradle/`) pour build hors-ligne

Utilisation : `git clone` du dépôt à côté du kit, copier `keystore.properties` à la racine du clone, puis `.\tools\build-publish.ps1`.
Flux : je modifie le code sur GitHub -> tu fais `build-publish.ps1` sur le PC -> la release est publiée et l'app se met à jour via l'onglet MAJ.
