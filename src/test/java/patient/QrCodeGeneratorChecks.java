package patient;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.FileAlreadyExistsException;
import java.util.Arrays;
import javax.imageio.ImageIO;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import patient.qrcode.QrCodeGenerator;
import patient.config.PatientFilesConfig;

/** Round-trip checks on the actual compressed JPEG, not just its uncompressed pixels. */
public final class QrCodeGeneratorChecks {
    static void check(boolean value) { if (!value) throw new AssertionError(); }
    static void verify(QrCodeGenerator generator, URI url, Path file) throws Exception {
        generator.generate(url, file);
        if (Files.getFileAttributeView(file, java.nio.file.attribute.PosixFileAttributeView.class) != null) {
            check(Files.getPosixFilePermissions(file).equals(
                java.nio.file.attribute.PosixFilePermissions.fromString("rw-r--r--")));
        }
        byte[] bytes = Files.readAllBytes(file);
        check((bytes[0]&255)==255 && (bytes[1]&255)==216); // JPEG signature
        var image = ImageIO.read(file.toFile());
        check(image != null && image.getWidth() >= 400 && image.getHeight() >= 400);
        check((image.getRGB(0,0)&0xFFFFFF)==0xFFFFFF);
        var bitmap = new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image)));
        check(new MultiFormatReader().decode(bitmap).getText().equals(url.toASCIIString()));
    }
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("patient-qr-check-");
        try {
            var generator = new QrCodeGenerator();
            var config = new PatientFilesConfig(URI.create("http://localhost:77/patient"), root, URI.create("http://cdn.local/patient"));
            Path file = config.qrCodePath(12);
            verify(generator, config.patientPageUrl(12), file);
            byte[] original = Files.readAllBytes(file);
            try { generator.generate(config.patientPageUrl(13), file); throw new AssertionError(); }
            catch (FileAlreadyExistsException expected) {}
            check(Arrays.equals(original,Files.readAllBytes(file)));
            verify(generator, URI.create("https://example.com/patient/42?name=Élodie&next=%2Ffiche"), root.resolve("unicode.jpeg"));
            try { generator.generate(URI.create("file:///etc/passwd"), root.resolve("invalid.jpeg")); throw new AssertionError(); }
            catch (IllegalArgumentException expected) {}
            try { generator.generate(URI.create("https://example.com/"+"x".repeat(10000)),root.resolve("too-long.jpeg")); throw new AssertionError(); }
            catch (IOException expected) {}
            check(!Files.exists(root.resolve("invalid.jpeg")) && !Files.exists(root.resolve("too-long.jpeg")));
            try (var paths = Files.walk(root)) { check(paths.noneMatch(p -> p.getFileName().toString().startsWith(".qrcode-"))); }
            System.out.println("QR JPEG : décodage exact, caractères encodés, dossiers, marge, préservation des fichiers et erreurs vérifiés.");
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }
}
