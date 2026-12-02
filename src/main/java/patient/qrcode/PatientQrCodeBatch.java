package patient.qrcode;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import patient.config.PatientFilesConfig;
import patient.model.Patient;

/** Processes API results independently so one patient's failure does not stop the batch. */
public final class PatientQrCodeBatch {
    private final PatientFilesConfig config;
    private final QrCodeGenerator generator = new QrCodeGenerator();

    public record Summary(int total, int created, int skipped, int failed) {}

    public PatientQrCodeBatch(PatientFilesConfig config) { this.config = config; }

    public Summary generateAll(List<Patient> patients, PrintStream out, PrintStream errors)
            throws InterruptedException {
        int created = 0, skipped = 0, failed = 0;
        for (Patient patient : patients) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
            String label = patient == null ? "inconnu" : Integer.toString(patient.id());
            try {
                if (patient == null) throw new IllegalArgumentException("Patient absent de la réponse API.");
                Path target = config.qrCodePath(patient.id());
                if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                    requireRegularFile(target);
                    skipped++;
                    out.println("Patient " + label + " : QR code déjà présent.");
                    continue;
                }
                try {
                    generator.generate(config.patientPageUrl(patient.id()), target);
                    created++;
                    out.println("Patient " + label + " : QR code créé — " + target);
                } catch (FileAlreadyExistsException e) {
                    // Another run may have created the image since the initial check.
                    requireRegularFile(target);
                    skipped++;
                    out.println("Patient " + label + " : QR code déjà présent.");
                }
            } catch (IOException | IllegalArgumentException | SecurityException e) {
                failed++;
                errors.println("Patient " + label + " : erreur — " + e.getMessage());
            }
        }
        return new Summary(patients.size(), created, skipped, failed);
    }

    private static void requireRegularFile(Path target) throws IOException {
        if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Le chemin du QR code est occupé par un dossier ou un lien : " + target);
        }
    }
}
