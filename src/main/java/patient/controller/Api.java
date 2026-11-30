package patient.controller;

import java.util.Map;
import java.util.function.Supplier;
import autumn.binding.BindingException;
import autumn.mapping.HttpResponse;
import autumn.mapping.MySession;
import patient.security.Csrf;

final class Api {
    private Api() {}
    static HttpResponse ok(Object data, int status) {
        return new HttpResponse(Map.of("success", true, "data", data)).status(status).header("Cache-Control", "no-store");
    }
    static HttpResponse error(int status, String message) {
        return new HttpResponse(Map.of("success", false, "error", message)).status(status).header("Cache-Control", "no-store");
    }
    static HttpResponse result(Supplier<Object> action, int status) {
        try {
            Object value = action.get();
            return value == null ? error(404, "Patient introuvable") : ok(value, status);
        } catch (BindingException e) { return error(400, e.getMessage()); }
    }
    static HttpResponse mutation(MySession session, String csrfToken, Supplier<Object> action, int status) {
        if (!Csrf.valid(session, csrfToken)) return error(403, "La session de sécurité est invalide. Actualisez la page et réessayez.");
        return result(action, status);
    }
}
