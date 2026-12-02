package patient.qrcode;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Map;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

/** Creates a JPEG from a URL, without accessing the API, database or target page. */
public final class QrCodeGenerator {
    private static final int SIZE = 400;

    /** Creates parent directories; an existing destination is never overwritten. */
    public void generate(URI content, Path destination) throws IOException {
        if (content == null || !("http".equalsIgnoreCase(content.getScheme())
                || "https".equalsIgnoreCase(content.getScheme()))
                || content.getHost() == null || content.getUserInfo() != null) {
            throw new IllegalArgumentException("Le contenu doit être une URL HTTP ou HTTPS sans identifiants.");
        }
        BitMatrix matrix;
        try {
            matrix = new QRCodeWriter().encode(content.toASCIIString(), BarcodeFormat.QR_CODE, SIZE, SIZE,
                Map.of(EncodeHintType.MARGIN, 4, EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M));
        } catch (WriterException e) {
            throw new IOException("L’URL ne peut pas être encodée dans un QR code.", e);
        }
        BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < matrix.getHeight(); y++) {
            for (int x = 0; x < matrix.getWidth(); x++) {
                image.setRGB(x, y, matrix.get(x, y) ? 0x000000 : 0xFFFFFF);
            }
        }
        Path target = destination.toAbsolutePath().normalize();
        Files.createDirectories(target.getParent());
        Path temporary = Files.createTempFile(target.getParent(), ".qrcode-", ".jpeg");
        try {
            writeJpeg(image, temporary);
            // Set the final mode before publication: owner writes, Apache can read.
            if (Files.getFileAttributeView(temporary, PosixFileAttributeView.class) != null) {
                Files.setPosixFilePermissions(temporary, PosixFilePermissions.fromString("rw-r--r--"));
            }
            // Publish only a completed file. No REPLACE_EXISTING: preserve existing images.
            Files.move(temporary, target);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void writeJpeg(BufferedImage image, Path file) throws IOException {
        var writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) throw new IOException("Aucun encodeur JPEG n’est disponible.");
        ImageWriter writer = writers.next();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(file.toFile())) {
            if (output == null) throw new IOException("Impossible d’ouvrir le fichier JPEG.");
            writer.setOutput(output);
            ImageWriteParam parameters = writer.getDefaultWriteParam();
            parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            parameters.setCompressionQuality(1.0f);
            writer.write(null, new IIOImage(image, null, null), parameters);
        } finally {
            writer.dispose();
        }
    }
}
