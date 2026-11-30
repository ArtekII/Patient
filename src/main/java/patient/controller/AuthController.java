package patient.controller;

import java.util.Map;
import autumn.annotation.*;
import autumn.mapping.HttpResponse;
import autumn.mapping.MySession;
import patient.config.Database;
import patient.dao.AccountDao;
import patient.dao.AccountDao.Account;
import patient.service.AuthService;
import patient.security.Csrf;

@Controller(path = "/auth")
public final class AuthController {
    @WebApiRest @UrlMapping(value = "/csrf")
    public HttpResponse csrf(MySession session) {
        return Api.ok(Map.of("csrfToken", Csrf.issue(session)), 200);
    }

    @WebApiRest @UrlMapping(value = "/login", method = "POST")
    public HttpResponse login(String email, String password, String csrfToken, MySession session) {
        if (!Csrf.valid(session, csrfToken)) return Api.error(403, "La session de sécurité est invalide. Actualisez la page et réessayez.");
        Account account = new AuthService(new AccountDao(Database.jdbc())).authenticate(email, password);
        if (account == null) return Api.error(401, "Adresse e-mail ou mot de passe incorrect.");
        // Setting auth.user rotates the session ID through Autumn.
        session.setAttribute(Auth.USER_ATTRIBUTE, account.id());
        session.setAttribute(Auth.ROLE_ATTRIBUTE, account.role());
        return Api.ok(Map.of("id", account.id(), "role", account.role(), "csrfToken", Csrf.renew(session)), 200);
    }

    @Auth @WebApiRest @UrlMapping(value = "/logout", method = "POST")
    public HttpResponse logout(String csrfToken, MySession session) {
        if (!Csrf.valid(session, csrfToken)) return Api.error(403, "La session de sécurité est invalide. Actualisez la page et réessayez.");
        session.invalidate();
        return Api.ok(Map.of("loggedOut", true), 200);
    }
}
