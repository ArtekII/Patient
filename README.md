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
