package patient;

import java.net.URI;
import java.nio.file.Path;
import patient.config.PatientFilesConfig;

/** No database, Apache or filesystem writes needed. */
public final class PatientFilesChecks {
    private static void check(boolean condition) { if (!condition) throw new AssertionError(); }
    private static void rejects(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Invalid configuration accepted");
    }
    public static void main(String[] args) {
        var config = new PatientFilesConfig(URI.create("http://localhost:77/patient/"),
            Path.of("/usr/local/cdn/patient"), URI.create("http://cdn.local/patient///"));
        check(config.patientPageUrl(12).toString().equals("http://localhost:77/patient/12"));
        check(config.patientDirectory(12).equals(Path.of("/usr/local/cdn/patient/12")));
        check(config.qrCodePath(12).equals(Path.of("/usr/local/cdn/patient/12/qrcode/12-qrcode.jpeg")));
        check(config.qrCodeUrl(12).toString().equals("http://cdn.local/patient/12/qrcode/12-qrcode.jpeg"));
        rejects(() -> config.qrCodePath(0));
        rejects(() -> config.patientPageUrl(-1));
        rejects(() -> config.qrCodeUrl(-1));
        rejects(() -> new PatientFilesConfig(URI.create("file:///tmp/patient"), Path.of("/tmp"), config.filesBaseUrl()));
        rejects(() -> new PatientFilesConfig(URI.create("https://example.com/patient?x=1"), Path.of("/tmp"), config.filesBaseUrl()));
        rejects(() -> new PatientFilesConfig(config.patientPageBaseUrl(), Path.of("relative"), config.filesBaseUrl()));
        var loaded = PatientFilesConfig.load();
        check(loaded.patientPageUrl(12).toString().equals("http://localhost:77/patient/12"));
        check(loaded.qrCodePath(12).equals(Path.of("/usr/local/cdn/patient/12/qrcode/12-qrcode.jpeg")));
        check(loaded.qrCodeUrl(12).toString().equals("http://cdn.local/patient/12/qrcode/12-qrcode.jpeg"));
        System.out.println("Configuration patients : lecture du fichier, chemins, URL et validation vérifiés.");
    }
}
