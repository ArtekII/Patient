package patient.client;

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import autumn.config.Configuration;
import autumn.http.HttpClientHelper;
import autumn.utils.Json;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import patient.model.Patient;

/** One session per instance; intended for sequential use by the standalone program. */
public final class PatientApiClient implements AutoCloseable {
    private static final Duration TIMEOUT = Duration.ofSeconds(20);
    private final String baseUrl;
    private final HttpClientHelper http;
    private String csrfToken;

    private record ApiResponse<T>(boolean success, T data, String error) {}
    private record SessionData(String role, String csrfToken) {}

    public PatientApiClient() {
        this(Configuration.loadResource("qr-generator.properties").getRequired("patient.api.base-url"));
    }

    public PatientApiClient(String baseUrl) {
        URI uri = URI.create(baseUrl.trim());
        if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("L’adresse de l’API doit être une URL HTTP ou HTTPS.");
        }
        this.baseUrl = uri.toString().replaceAll("/+$", "");
        HttpClient client = HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ORIGINAL_SERVER))
            .connectTimeout(Duration.ofSeconds(10))
            .build();
        http = new HttpClientHelper(client, TIMEOUT);
    }

    public void login(String email, String password) throws IOException, InterruptedException {
        if (csrfToken != null) throw new IllegalStateException("Une session est déjà ouverte. Déconnectez-vous d’abord.");
        if (email == null || email.isBlank() || password == null || password.isEmpty()) {
            throw new IllegalArgumentException("L’adresse e-mail et le mot de passe sont obligatoires.");
        }
        String initialToken = token(read(http.get(baseUrl + "/auth/csrf"),
            new TypeToken<ApiResponse<SessionData>>() {}));
        SessionData session = read(http.postForm(baseUrl + "/auth/login", Map.of(
            "email", email, "password", password, "csrfToken", initialToken)),
            new TypeToken<ApiResponse<SessionData>>() {});
        csrfToken = token(session);
        if (!"ADMIN".equals(session.role())) {
            IOException denied = new IOException("Un compte administrateur est requis.");
            try { logout(); } catch (IOException e) { denied.addSuppressed(e); }
            throw denied;
        }
    }

    public List<Patient> getAll() throws IOException, InterruptedException {
        requireSession();
        return read(http.get(baseUrl + "/admin/patients"),
            new TypeToken<ApiResponse<List<Patient>>>() {});
    }

    public void logout() throws IOException, InterruptedException {
        if (csrfToken == null) return;
        read(http.postForm(baseUrl + "/auth/logout", Map.of("csrfToken", csrfToken)),
            new TypeToken<ApiResponse<Map<String, Boolean>>>() {});
        csrfToken = null;
    }

    @Override
    public void close() throws IOException, InterruptedException { logout(); }

    private static <T> T read(java.net.http.HttpResponse<String> response, TypeToken<ApiResponse<T>> type)
            throws IOException {
        HttpClientHelper.checkStatus(response);
        ApiResponse<T> result;
        try { result = Json.fromJson(response.body(), type); }
        catch (JsonParseException e) { throw new IOException("Réponse JSON de l’API invalide."); }
        if (result == null || !result.success() || result.data() == null) {
            throw new IOException("L’API n’a pas renvoyé de résultat valide.");
        }
        return result.data();
    }

    private static String token(SessionData data) throws IOException {
        if (data.csrfToken() == null || data.csrfToken().isBlank()) {
            throw new IOException("La réponse de l’API ne contient pas de jeton CSRF.");
        }
        return data.csrfToken();
    }

    private void requireSession() {
        if (csrfToken == null) throw new IllegalStateException("Connectez-vous avant de récupérer les patients.");
    }
}
