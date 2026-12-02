package patient.cli;

import java.io.Console;
import java.io.IOException;
import java.util.Arrays;
import patient.config.PatientFilesConfig;
import patient.qrcode.PatientQrCodeBatch;
import patient.client.PatientApiClient;

/** Standalone batch: API login, patient retrieval, missing QR generation and logout. */
public final class MainQrCode {
    public static void main(String[] args) {
        int status = run();
        if (status != 0) System.exit(status);
    }

    private static int run() {
        Console console = System.console();
        if (console == null) {
            System.err.println("Lancez ce programme depuis un terminal interactif.");
            return 1;
        }
        String email = console.readLine("Adresse e-mail administrateur : ");
        char[] password = console.readPassword("Mot de passe : ");
        if (email == null || password == null) {
            if (password != null) Arrays.fill(password, '\0');
            return 1;
        }
        PatientQrCodeBatch.Summary summary;
        try (PatientApiClient api = new PatientApiClient()) {
            PatientFilesConfig config = PatientFilesConfig.load();
            api.login(email, new String(password));
            Arrays.fill(password, '\0');
            var patients = api.getAll();
            System.out.println("Connexion administrateur réussie.");
            System.out.println(patients.size() + " patient(s) récupéré(s).");
            System.out.println("Dossier des documents : " + config.filesDirectory());
            summary = new PatientQrCodeBatch(config).generateAll(patients, System.out, System.err);
            System.out.println("Bilan : " + summary.total() + " patient(s), "
                + summary.created() + " QR code(s) créé(s), " + summary.skipped()
                + " déjà présent(s), " + summary.failed() + " erreur(s).");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Traitement interrompu.");
            return 1;
        } catch (IOException | IllegalArgumentException | IllegalStateException e) {
            System.err.println("Échec : " + e.getMessage());
            return 1;
        } finally { Arrays.fill(password, '\0'); }
        System.out.println("Session fermée.");
        return summary.failed() == 0 ? 0 : 2;
    }
}

// java -Djava.awt.headless=true   -cp 'build/WEB-INF/classes:lib/*' patient.cli.MainQrCode
