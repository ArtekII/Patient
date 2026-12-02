package patient.config;

import java.net.URI;
import java.nio.file.Path;
import autumn.config.Configuration;

/** Shared configuration for the web application and the future standalone generator. */
public record PatientFilesConfig(URI patientPageBaseUrl, Path filesDirectory, URI filesBaseUrl) {
    public PatientFilesConfig {
        patientPageBaseUrl = baseUrl(patientPageBaseUrl);
        filesBaseUrl = baseUrl(filesBaseUrl);
        if (filesDirectory == null || !filesDirectory.isAbsolute()) {
            throw new IllegalArgumentException("Le répertoire des documents doit être un chemin absolu.");
        }
        filesDirectory = filesDirectory.normalize();
    }

    /** Reads the single configuration file shared by both programs. */
    public static PatientFilesConfig load() {
        Configuration config = Configuration.loadResource("patient-files.properties");
        return new PatientFilesConfig(
            URI.create(config.getRequired("patient.page.base-url").trim()),
            Path.of(config.getRequired("patient.files.directory").trim()),
            URI.create(config.getRequired("patient.files.base-url").trim()));
    }

    public URI patientPageUrl(int patientId) {
        return URI.create(patientPageBaseUrl + "/" + validId(patientId));
    }

    public Path patientDirectory(int patientId) {
        return filesDirectory.resolve(Integer.toString(validId(patientId)));
    }

    public Path qrCodePath(int patientId) {
        return patientDirectory(patientId).resolve("qrcode").resolve(fileName(patientId));
    }

    public URI qrCodeUrl(int patientId) {
        return URI.create(filesBaseUrl + "/" + validId(patientId) + "/qrcode/" + fileName(patientId));
    }

    private static String fileName(int id) { return validId(id) + "-qrcode.jpeg"; }

    private static int validId(int id) {
        if (id < 1) throw new IllegalArgumentException("L’identifiant du patient doit être strictement positif.");
        return id;
    }

    private static URI baseUrl(URI uri) {
        if (uri == null || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || uri.getUserInfo() != null || uri.getRawQuery() != null
                || uri.getRawFragment() != null) {
            throw new IllegalArgumentException("Une URL HTTP ou HTTPS sans identifiants, paramètres ni fragment est requise.");
        }
        String value = uri.toASCIIString();
        while (value.endsWith("/")) value = value.substring(0, value.length() - 1);
        return URI.create(value);
    }

}
