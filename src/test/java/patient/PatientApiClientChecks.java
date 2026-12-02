package patient;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import patient.client.PatientApiClient;
import autumn.http.HttpStatusException;

/** Local HTTP stub: verifies real cookie handling, form encoding and response parsing. */
public final class PatientApiClientChecks {
    static void check(boolean value) { if (!value) throw new AssertionError(); }
    static Map<String,String> form(HttpExchange exchange) throws IOException {
        check(exchange.getRequestHeaders().getFirst("Content-Type").startsWith("application/x-www-form-urlencoded"));
        Map<String,String> values = new HashMap<>();
        for (String field : new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).split("&")) {
            String[] pair = field.split("=",2);
            values.put(URLDecoder.decode(pair[0],StandardCharsets.UTF_8), URLDecoder.decode(pair[1],StandardCharsets.UTF_8));
        }
        return values;
    }
    static void reply(HttpExchange exchange,int status,String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type","application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status,bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        AtomicReference<Throwable> serverFailure = new AtomicReference<>();
        AtomicInteger logouts = new AtomicInteger();
        AtomicReference<String> mode = new AtomicReference<>("ok");
        server.createContext("/Patients/", exchange -> {
            try {
                String path = exchange.getRequestURI().getPath();
                String cookie = exchange.getRequestHeaders().getFirst("Cookie");
                if (path.endsWith("/auth/csrf")) {
                    exchange.getResponseHeaders().add("Set-Cookie","JSESSIONID=initial; Path=/Patients; HttpOnly");
                    reply(exchange,200,"{\"success\":true,\"data\":{\"csrfToken\":\"before\"}}");
                } else if (path.endsWith("/auth/login")) {
                    check(cookie != null && cookie.contains("JSESSIONID=initial"));
                    Map<String,String> fields = form(exchange);
                    check(fields.get("csrfToken").equals("before"));
                    check(fields.get("email").equals("admin+test@example.com"));
                    if (!fields.get("password").equals("Päss +&=word!")) {
                        reply(exchange,401,"{\"success\":false,\"error\":\"Connexion refusée\"}");return;
                    }
                    exchange.getResponseHeaders().add("Set-Cookie","JSESSIONID=rotated; Path=/Patients; HttpOnly");
                    String role = mode.get().equals("patient") ? "PATIENT" : "ADMIN";
                    reply(exchange,200,"{\"success\":true,\"data\":{\"role\":\""+role+"\",\"csrfToken\":\"after\"}}");
                } else if (path.endsWith("/admin/patients")) {
                    check(cookie != null && cookie.contains("JSESSIONID=rotated"));
                    if (mode.get().equals("bad-json")) { reply(exchange,200,"invalid json");return; }
                    reply(exchange,200,"{\"success\":true,\"data\":[{\"id\":12,\"nom\":\"Rakoto\",\"prenom\":\"Aina\",\"email\":\"aina@example.com\"}]}");
                } else if (path.endsWith("/auth/logout")) {
                    check(cookie != null && cookie.contains("JSESSIONID=rotated"));
                    check(form(exchange).get("csrfToken").equals("after"));
                    logouts.incrementAndGet();
                    reply(exchange,200,"{\"success\":true,\"data\":{\"loggedOut\":true}}");
                } else throw new AssertionError(path);
            } catch (Throwable error) {
                serverFailure.set(error);
                reply(exchange,500,"{}");
            }
        });
        server.start();
        String base = "http://127.0.0.1:"+server.getAddress().getPort()+"/Patients/";
        try {
            try (var api = new PatientApiClient(base)) {
                try { api.getAll(); throw new AssertionError(); } catch (IllegalStateException expected) {}
                try { api.login("admin+test@example.com","wrong"); throw new AssertionError(); }
                catch (HttpStatusException expected) { check(expected.getResponse().statusCode()==401); }
                api.login("admin+test@example.com","Päss +&=word!");
                var patients = api.getAll();
                check(patients.size()==1 && patients.get(0).id()==12 && patients.get(0).prenom().equals("Aina"));
                var directory = java.nio.file.Files.createTempDirectory("patient-api-batch-");
                try (var log = new java.io.PrintStream(new java.io.ByteArrayOutputStream())) {
                    var config = new patient.config.PatientFilesConfig(
                        java.net.URI.create("http://localhost:77/patient"), directory,
                        java.net.URI.create("http://cdn.local/patient"));
                    var batch = new patient.qrcode.PatientQrCodeBatch(config);
                    check(batch.generateAll(patients,log,log).created()==1);
                    check(batch.generateAll(api.getAll(),log,log).skipped()==1);
                    check(java.nio.file.Files.isRegularFile(config.qrCodePath(12)));
                } finally {
                    try (var files = java.nio.file.Files.walk(directory)) {
                        for (var path : files.sorted(java.util.Comparator.reverseOrder()).toList()) java.nio.file.Files.delete(path);
                    }
                }
                mode.set("bad-json");
                try { api.getAll(); throw new AssertionError(); } catch (IOException expected) {}
            }
            check(logouts.get()==1);
            mode.set("patient");
            try (var api = new PatientApiClient(base)) {
                try { api.login("admin+test@example.com","Päss +&=word!"); throw new AssertionError(); }
                catch (IOException expected) { check(expected.getMessage().contains("administrateur")); }
            }
            check(logouts.get()==2);
            if (serverFailure.get()!=null) throw new AssertionError(serverFailure.get());
            System.out.println("Client API : cookies, rotation, formulaires UTF-8, jeton renouvelé, JSON, génération par lot, erreurs et déconnexion vérifiés.");
        } finally { server.stop(0); }
    }
}
