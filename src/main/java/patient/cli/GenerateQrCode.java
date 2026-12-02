package patient.cli;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import patient.config.PatientFilesConfig;
import patient.qrcode.QrCodeGenerator;

/** Step 3: generate one patient's configured URL at an explicitly chosen destination. */
public final class GenerateQrCode {
    public static void main(String[] args) {
        if (args.length != 2) {
            System.err.println("Usage : patient.cli.GenerateQrCode <id-patient> <fichier.jpeg>");
            System.exit(1);
        }
        try {
            int id = Integer.parseInt(args[0]);
            URI url = PatientFilesConfig.load().patientPageUrl(id);
            Path destination = Path.of(args[1]);
            new QrCodeGenerator().generate(url, destination);
            System.out.println("QR code créé : " + destination.toAbsolutePath());
            System.out.println("URL encodée : " + url);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Échec de la génération : " + e.getMessage());
            System.exit(1);
        }
    }
}
