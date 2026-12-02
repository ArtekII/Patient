package patient;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import patient.config.PatientFilesConfig;
import patient.model.Patient;
import patient.qrcode.PatientQrCodeBatch;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import javax.imageio.ImageIO;

public final class PatientQrCodeBatchChecks {
    private static void check(boolean condition) { if (!condition) throw new AssertionError(); }
    private static Patient patient(int id) { return new Patient(id,"Nom","Prénom",null,null,"test@example.com"); }
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("patient-qr-batch-");
        try (var log = new PrintStream(new ByteArrayOutputStream())) {
            var config = new PatientFilesConfig(URI.create("http://localhost:77/patient"),root,URI.create("http://cdn.local/patient"));
            var batch = new PatientQrCodeBatch(config);
            var patients = List.of(patient(12),patient(13));
            check(batch.generateAll(patients,log,log).equals(new PatientQrCodeBatch.Summary(2,2,0,0)));
            byte[] original = Files.readAllBytes(config.qrCodePath(12));
            var modified = Files.getLastModifiedTime(config.qrCodePath(12));
            var bitmap = new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(ImageIO.read(config.qrCodePath(12).toFile()))));
            check(new MultiFormatReader().decode(bitmap).getText().equals(config.patientPageUrl(12).toString()));
            check(batch.generateAll(patients,log,log).equals(new PatientQrCodeBatch.Summary(2,0,2,0)));
            check(Arrays.equals(original,Files.readAllBytes(config.qrCodePath(12))));
            check(modified.equals(Files.getLastModifiedTime(config.qrCodePath(12))));
            // An obstruction for one patient must not prevent a subsequent valid patient.
            Files.writeString(root.resolve("14"),"blocked directory");
            check(batch.generateAll(List.of(patient(14),patient(15)),log,log)
                .equals(new PatientQrCodeBatch.Summary(2,1,0,1)));
            Files.createDirectories(config.qrCodePath(16));
            check(batch.generateAll(List.of(patient(16),patient(0),patient(17)),log,log)
                .equals(new PatientQrCodeBatch.Summary(3,1,0,2)));
            check(batch.generateAll(List.of(),log,log).equals(new PatientQrCodeBatch.Summary(0,0,0,0)));
            Thread.currentThread().interrupt();
            try { batch.generateAll(patients,log,log); throw new AssertionError(); }
            catch (InterruptedException expected) {} finally { Thread.interrupted(); }
            System.out.println("Lot QR : création, décodage, relance sans modification, poursuite après erreur et bilan vérifiés.");
        } finally {
            try (var files = Files.walk(root)) {
                for (Path path : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }
}
