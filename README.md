# Patient — Autumn + Spring JDBC

Requires Java 21, a Jakarta-compatible Tomcat, and PostgreSQL.

## Database configuration

Copy `src/main/.env.example` to `src/main/.env` if you do not already have one,
then enter your PostgreSQL database URL, username and password. Existing files
are preserved. Plain `KEY=value` and `export KEY='value'` lines are accepted;
shell expansion is not performed. Environment variables override file values.

When running from the project directory, the application reads `src/main/.env`.
When built locally with `deploy.sh`, the WAR records the absolute location of
that external file (not its contents), so Tomcat can find it from any working
directory. Rebuild and redeploy after this configuration change.
For deployment on another machine, override this location in Tomcat's `bin/setenv.sh`:

```bash
export DB_CONFIG_FILE='/home/itu/Bureau/S5/MrNaina/PROJET_PATIENT/Patient/src/main/.env'
```

Restart Tomcat after changing its environment. Credentials are excluded from Git
and from the WAR.

Create your database and role if needed, then create the table using your actual
host, database and username (psql prompts for the password):

```bash
psql -h localhost -U patient -d patient -W -v ON_ERROR_STOP=1 -f sql/init.sql
```

## Build and check

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
bash deploy.sh --build-only
```

Spring modules in `lib/` use version `7.0.0-M8`. The JDBC and transaction jars
must be binary artifacts, not `-javadoc.jar` files. Replaced jars are kept in
`lib/unused/` and are excluded from compilation and packaging. The Servlet API
is used for compilation and supplied by Tomcat at runtime.

## Browser views

Open `http://localhost:8080/TestAutumn/login` after deployment (adjust the host
and port for your Tomcat). The application root also displays the login page.
Sign in with an administrator account to open `/TestAutumn/patients`.

The patient screen supports viewing details, searching by name/email/phone,
creating accounts, updating profiles, and confirming deletions. It includes
loading states, validation errors, and sign out. JavaScript must be enabled.
The views use Autumn `ModelAndView` and JSP templates under `WEB-INF/views`;
forms call the existing JSON endpoints with session cookies and CSRF tokens.
Unauthenticated page visits redirect to login, and non-admin users cannot open
the patient screen. API authorization remains enforced by Autumn `@Auth`.

## Patient administration

Autumn handles controllers, routes, parameter binding and JSON rendering. Spring
`JdbcTemplate` handles database access; this is not a Spring MVC or Spring Data
application. The flow is `PatientController → PatientService → PatientDao → Database`.
The old `PatientRepository` queried a nonexistent `patient` table and was removed.
Patients are rows in your existing `utilisateur` table with `role = 'PATIENT'`.
Every read, update and delete is scoped to that role, so these endpoints cannot
modify administrator accounts. `sql/init.sql` is intended for a fresh database.

Authentication uses Autumn's `@Auth` and `MySession`, with accounts loaded from
`utilisateur` using Spring JDBC. No Tomcat realm or BASIC authentication is needed.
Application Java code does not import Servlet classes. `web.xml` registers Autumn's
own listener and front controller; Autumn still requires Tomcat and the Servlet API
at runtime. Servlet mocks in the standalone tests exercise Autumn's runtime behavior.
Use HTTPS for deployed login sessions.

All routes below are relative to `/TestAutumn`. Responses are JSON.

| Method | Route | Parameters |
| --- | --- | --- |
| GET | `/admin/patients` | none |
| GET | `/admin/patients/show` | `id` |
| POST | `/admin/patients/create` | `nom`, `prenom`, `email`, `password`; optional `dateNaissance`, `numero` |
| POST | `/admin/patients/update` | `id`, `nom`, `prenom`, `email`; optional `dateNaissance`, `numero` |
| POST | `/admin/patients/delete` | `id` |

POST parameters use `application/x-www-form-urlencoded`, not a JSON body, to
match Autumn's binder. Dates use `YYYY-MM-DD`. Update replaces profile fields;
omitted optional fields become null. Update preserves the password and role.
Creation requires a password of at least 12 characters and stores a salted
PBKDF2-HMAC-SHA256 hash (600,000 iterations), never returned in responses.
Future patient login code must verify this hash format.

## Login, logout and CSRF

1. `GET /TestAutumn/auth/csrf` and retain the session cookie. The JSON response's
   `data.csrfToken` is needed for login.
2. `POST /TestAutumn/auth/login` with form parameters `email`, `password`, and
   `csrfToken`. Credentials are verified against `utilisateur.mot_de_passe_hash`.
   The response supplies `data.id`, `data.role`, and a **new** `data.csrfToken`.
   Retain the updated session cookie: Autumn rotates the session ID on login.
3. Send that cookie on all patient requests. Include the new `csrfToken` form
   parameter on every create, update, or delete request.
4. `POST /TestAutumn/auth/logout` with the cookie and `csrfToken` invalidates the
   session. Get a new CSRF token before logging in again.

`GET /auth/csrf` also retrieves the current token for an existing session. CSRF
checks cover login and logout as well as all patient mutations. Tokens are form
parameters, not custom headers. Login takes the role from the database, never from
a submitted role field. Autumn returns 401 for unauthenticated protected requests
and 403 for users without `ADMIN`.

Success responses use `{"success":true,"data":...}`. Create returns HTTP 201;
other successful operations return 200. Invalid input returns 400, unknown patients
404, invalid credentials 401, and invalid CSRF tokens 403. Unexpected failures use
Autumn's HTTP 500 handler. Responses created by application controllers include
`Cache-Control: no-store`.

## Provision an administrator

No administrator or default password is created automatically. Generate a password
hash from an interactive terminal after building:

```bash
"$JAVA_HOME/bin/java" -cp 'build/WEB-INF/classes:lib/*' patient.security.Passwords
```

The command prompts for a password without echoing it. In `psql`, insert the
administrator using that generated hash:

```sql
\prompt 'Administrator email: ' admin_email
\prompt 'Generated password hash: ' admin_hash
INSERT INTO utilisateur (nom, prenom, email, mot_de_passe_hash, role)
VALUES ('Admin', 'Admin', :'admin_email', :'admin_hash', 'ADMIN');
```

Existing accounts must use the supported `pbkdf2-sha256$iterations$salt$hash`
format; other hash formats do not authenticate. Password changes are outside these CRUD endpoints.

Run the standalone checks after building (no database is needed):

```bash
"$JAVA_HOME/bin/javac" -cp 'build/WEB-INF/classes:lib/*' -d /tmp/patient-checks src/test/java/patient/PatientChecks.java
"$JAVA_HOME/bin/java" -cp '/tmp/patient-checks:build/WEB-INF/classes:lib/*' patient.PatientChecks
```

The checks cover Autumn route discovery, patient-only SQL, password hashing,
input validation, Autumn admin authorization, session ID rotation, CSRF checks,
and session invalidation on logout. Live PostgreSQL and Tomcat integration still
require your local database and application server setup.


## Donnees de test

Apres avoir cree les tables avec `sql/init.sql`, charger les comptes fictifs :

```bash
psql -h localhost -U patient -d patient -W -v ON_ERROR_STOP=1 -f sql/test-data.sql
```

Adapter l'hote, l'utilisateur et la base a votre configuration. Ce fichier ajoute
un administrateur et cinq patients (dont des profils avec des champs optionnels
vides). Les mots de passe sont stockes avec le format PBKDF2 de l'application.

| Role | Email | Mot de passe de test |
| --- | --- | --- |
| ADMIN | `admin@example.com` | `AdminTest123!` |
| PATIENT | `aina.rakoto@example.com` | `PatientTest123!` |
| PATIENT | `hery.rabe@example.com` | `PatientTest123!` |
| PATIENT | `mialy.andria@example.com` | `PatientTest123!` |
| PATIENT | `tiana.rasoa@example.com` | `PatientTest123!` |
| PATIENT | `faly.randria@example.com` | `PatientTest123!` |

Le fichier peut etre rejoue : les emails deja presents sont ignores, sans modifier
les comptes existants. Si un de ces emails existe deja, son mot de passe reste
inchange. Ces identifiants publics sont reserves au developpement local.


### Erreur HTTP 500 a la connexion : DB_URL manquant

Si les logs Tomcat indiquent `Missing database setting: DB_URL`, le fichier
`.env` n'a pas ete trouve. Le script de build enregistre maintenant son chemin
absolu dans `database-config-path.txt` dans le WAR, sans embarquer les mots de
passe. Reconstruire et redeployer le WAR corrige le lancement depuis Tomcat.
`-Dpatient.db.config=/chemin/vers/.env` ou `DB_CONFIG_FILE` permet de remplacer
ce chemin (la propriete JVM est prioritaire). Les variables `DB_URL`, `DB_USER`
et `DB_PASSWORD` restent prioritaires sur les valeurs du fichier.

## Configuration des documents et QR codes — étape 1

Les trois paramètres sont définis dans `src/main/resources/patient-files.properties`.
`PatientFilesConfig.load()` est utilisable par l'application et par le futur
programme autonome, sans dépendre de Tomcat ni de la base. Le chargement utilise
`autumn.config.Configuration.loadResource("patient-files.properties")` et
`getRequired(...)` : Autumn lit le fichier UTF-8 et signale les paramètres
obligatoires absents ou vides. `PatientFilesConfig` conserve les règles de
construction et de validation des chemins et URL.

| Propriété | Valeur |
| --- | --- |
| `patient.page.base-url` | `http://localhost:77/patient` |
| `patient.files.directory` | `/usr/local/cdn/patient` |
| `patient.files.base-url` | `http://cdn.local/patient` |

Ce fichier est l'unique source de configuration pour les documents et QR codes.
Pour changer une adresse ou un dossier, modifier le fichier puis reconstruire
l'application. Les paramètres JVM et les variables d'environnement ne sont pas
utilisés pour ces trois valeurs.

Pour le patient 12, la configuration calcule :

- l'URL à encoder : `http://localhost:77/patient/12` ;
- son dossier : `/usr/local/cdn/patient/12` ;
- le fichier : `/usr/local/cdn/patient/12/qrcode/12-qrcode.jpeg` ;
- l'URL de l'image : `http://cdn.local/patient/12/qrcode/12-qrcode.jpeg`.

Le chemin doit être absolu et les URL doivent utiliser HTTP ou HTTPS. Les ID
non positifs sont refusés. Aucun dossier ni QR code n'est créé à cette étape.
`cdn.local` est une adresse prévue : sa résolution et le virtual host Apache
seront configurés à l'étape de diffusion. La page PHP sera créée ultérieurement.
Pour un scan depuis un téléphone, remplacer `localhost` par une adresse que
le téléphone peut joindre. Un changement d'URL encodée nécessitera la régénération
des images déjà créées.

Vérification sans base ni serveur de fichiers, après le build :

```bash
"$JAVA_HOME/bin/javac" -cp 'build/WEB-INF/classes:lib/*' -d /tmp/patient-checks src/test/java/patient/PatientFilesChecks.java
"$JAVA_HOME/bin/java" -cp '/tmp/patient-checks:build/WEB-INF/classes:lib/*' patient.PatientFilesChecks
```


## Client autonome de l’API — étape 2

`patient.client.PatientApiClient` utilise les helpers `autumn.http.HttpClientHelper`
et `autumn.utils.Json`. L’ancien utilitaire `HttpJsonClient` a été supprimé.
L’adresse de l’API est définie dans `src/main/resources/qr-generator.properties`.
Tomcat doit déjà exécuter l’application et la base doit contenir un administrateur.

Après compilation, lancer depuis un terminal interactif :

```bash
"$JAVA_HOME/bin/java" -cp 'build/WEB-INF/classes:lib/*' patient.cli.Main
```

Le client gère la connexion et la liste des patients. Le programme `Main` utilise
maintenant ce client pour le traitement complet de l’étape 4 décrit plus bas,
y compris la création des QR codes manquants. Utiliser HTTPS pour une API distante.
Le mot de passe n’est enregistré ni dans les ressources ni dans les arguments.

Le client conserve les cookies, y compris lors de la rotation de l’identifiant
de session. Il récupère le jeton CSRF avant connexion puis son remplaçant après
connexion. Les POST utilisent des formulaires URL-encodés, conformément au binder
Autumn. La réponse `success/data/error` reste un format propre à cette application.
Le client est prévu pour un usage séquentiel, avec une session par instance.

Test avec un serveur HTTP temporaire local, sans base de données :

```bash
"$JAVA_HOME/bin/javac" -cp 'build/WEB-INF/classes:lib/*' -d /tmp/patient-checks src/test/java/patient/PatientApiClientChecks.java
"$JAVA_HOME/bin/java" -cp '/tmp/patient-checks:build/WEB-INF/classes:lib/*' patient.PatientApiClientChecks
```

Le client utilise maintenant `HttpClientHelper.postForm(...)` pour l’encodage des
formulaires et `HttpClientHelper.checkStatus(...)` pour les erreurs HTTP.
Ces helpers sont fournis par la version actuelle d’Autumn. Les cookies restent
gérés par le même `HttpClient` et le format `success/data/error` reste traité
par le client propre au projet.

## Génération d’un QR code JPEG — étape 3

La génération utilise [ZXing](https://github.com/zxing/zxing), version 3.5.4.
Les dépendances `core` et `javase` sont installées dans `lib/` (ignoré par Git).
Pour les réinstaller sur une autre machine, le script télécharge les versions
fixées depuis Maven Central et vérifie leurs empreintes SHA-256 :

```bash
bash scripts/install-qr-dependencies.sh
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
bash deploy.sh --build-only
```

`patient.qrcode.QrCodeGenerator.generate(URI, Path)` encode une URL dans une
image JPEG d’au moins 400 × 400 pixels : modules noirs, fond blanc, marge de
quatre modules, correction d’erreurs M et qualité JPEG maximale. Les dossiers
parents sont créés si nécessaire. Le fichier est écrit dans un fichier temporaire
voisin puis déplacé à son emplacement final ; les fichiers existants ne sont pas
écrasés. Le fichier temporaire est supprimé même en cas d’échec.

Exemple avec la configuration existante :

```java
PatientFilesConfig config = PatientFilesConfig.load();
new QrCodeGenerator().generate(
    config.patientPageUrl(12),
    config.qrCodePath(12)
);
```

Pour essayer sans toucher au répertoire CDN ni à la base, générer une seule
image à une destination explicitement choisie :

```bash
"$JAVA_HOME/bin/java" -Djava.awt.headless=true -cp 'build/WEB-INF/classes:lib/*' \
  patient.cli.GenerateQrCode 12 /tmp/patient-qr-demo/12-qrcode.jpeg
```

Ce programme utilise l’URL patient du fichier `patient-files.properties`.
Il ne vérifie pas l’existence du patient en base et ne contacte pas la future
page PHP : l’ID sert uniquement à construire l’URL. Pour refaire cet essai,
choisir un autre fichier de destination ou supprimer manuellement l’ancien.
Le parcours de tous les patients et l’omission des QR codes présents sont
réalisés par `patient.cli.Main` à l’étape 4.

Vérification : génération, lecture et décodage des JPEG enregistrés pour retrouver
exactement les URL encodées, y compris avec des caractères échappés. Les tests
vérifient aussi les dossiers, les erreurs et la conservation d’un fichier existant.

```bash
"$JAVA_HOME/bin/javac" -cp 'build/WEB-INF/classes:lib/*' -d /tmp/patient-checks src/test/java/patient/QrCodeGeneratorChecks.java
"$JAVA_HOME/bin/java" -Djava.awt.headless=true -cp '/tmp/patient-checks:build/WEB-INF/classes:lib/*' patient.QrCodeGeneratorChecks
```


## Programme autonome complet — étape 4

`patient.cli.Main` coordonne maintenant l’ensemble du traitement :

1. Charger `patient-files.properties` et `qr-generator.properties` avec Autumn.
2. Demander les identifiants administrateur et se connecter à l’API.
3. Récupérer les patients par HTTP, sans accès direct à la base.
4. Pour chaque patient, calculer son chemin et générer le JPEG s’il manque.
5. Afficher le bilan, puis fermer la session API, y compris après une erreur.

Tomcat doit être démarré. Le compte exécutant le programme doit pouvoir créer
et écrire dans le répertoire `patient.files.directory`. Pour un essai local,
modifier cette propriété en `/tmp/patient-qr-batch`, puis reconstruire. Aucun
changement de droits système ni configuration Apache n’est effectué automatiquement.

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
bash deploy.sh --build-only
"$JAVA_HOME/bin/java" -Djava.awt.headless=true -cp 'build/WEB-INF/classes:lib/*' patient.cli.Main
```

Les dossiers sont créés au besoin. Les images existantes sont conservées sans
vérifier leur contenu ni leur URL : pour régénérer une image après un changement
d’URL, la retirer explicitement avant de relancer le programme. Un dossier ou un
lien à la place d’une image est signalé comme une erreur. Un échec pour un patient
n’empêche pas de traiter les suivants. Le bilan distingue créations, fichiers déjà
présents et erreurs. Une liste vide est acceptée.

Codes de sortie : `0` si tout a réussi (ou si les images existent déjà), `2` si
certains patients ont échoué, `1` en cas d’échec global (configuration, API,
authentification, interruption ou déconnexion).

Tests des créations, relances sans écrasement, erreurs par patient et bilan :

```bash
"$JAVA_HOME/bin/javac" -cp 'build/WEB-INF/classes:lib/*' -d /tmp/patient-checks src/test/java/patient/PatientQrCodeBatchChecks.java
"$JAVA_HOME/bin/java" -Djava.awt.headless=true -cp '/tmp/patient-checks:build/WEB-INF/classes:lib/*' patient.PatientQrCodeBatchChecks
```

Le test `PatientApiClientChecks` vérifie également le parcours API vers le
traitement par lot avec un serveur local simulé et un dossier temporaire.
L’exécution des tests n’ajoute aucune donnée dans la base ni dans le CDN.


## QR code sur la fiche et permissions JPEG

Le bouton « Voir » affiche le QR code du patient dans la fenêtre de détails.
L’URL de base du CDN provient de `patient-files.properties`, transmise à la vue
par `ViewController`. Le navigateur charge directement l’image depuis Apache,
sans passer par Spring JDBC ou une copie des images dans le WAR. Un lien permet
d’ouvrir l’image. Si elle manque ou si le CDN est inaccessible, un message
« QR code non disponible » remplace l’image.

Sur les systèmes POSIX (dont Linux), les nouveaux JPEG sont publiés avec le mode
`0644` : écriture par le propriétaire, lecture pour le groupe et les autres.
Ces droits sont appliqués au fichier temporaire avant son déplacement final,
ce qui supprime le besoin de `chmod` après génération. Sur les autres systèmes,
les permissions natives restent utilisées. Les dossiers parents doivent rester
traversables par Apache, conformément à la configuration du CDN.
Les images déjà présentes sont toujours conservées sans modifier leurs permissions.

Vérifier l’affichage et ses états sans navigateur :

```bash
node src/test/js/patient-qr-checks.cjs
```

`QrCodeGeneratorChecks` vérifie aussi le mode `0644` sur les systèmes POSIX,
en plus du décodage du JPEG. Après modification, reconstruire et redéployer
le WAR pour l’affichage ; utiliser les nouvelles classes compilées lors de la
prochaine exécution du programme autonome pour les permissions des nouveaux JPEG.
