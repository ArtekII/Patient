package patient.controller;

import autumn.annotation.Auth;
import autumn.mapping.MySession;
import autumn.mapping.HttpResponse;
import autumn.annotation.Controller;
import autumn.annotation.UrlMapping;
import autumn.annotation.WebApiRest;
import patient.config.Database;
import patient.dao.PatientDao;
import patient.service.PatientService;

@Auth(roles = {"ADMIN"})
@Controller(path = "/admin/patients")
public final class PatientController {
    // Autumn constructs controllers itself, so Spring MVC / @Autowired are not used.
    private PatientService service() { return new PatientService(new PatientDao(Database.jdbc())); }

    @WebApiRest @UrlMapping
    public HttpResponse list() { return Api.result(() -> service().list(), 200); }

    @WebApiRest @UrlMapping(value = "/show")
    public HttpResponse show(Integer id) { return Api.result(() -> service().get(id), 200); }

    @WebApiRest @UrlMapping(value = "/create", method = "POST")
    public HttpResponse create(String nom, String prenom, String dateNaissance, String numero,
                          String email, String password, MySession session, String csrfToken) {
        return Api.mutation(session, csrfToken, () -> service().create(nom, prenom, dateNaissance, numero, email, password), 201);
    }

    @WebApiRest @UrlMapping(value = "/update", method = "POST")
    public HttpResponse update(Integer id, String nom, String prenom, String dateNaissance,
                          String numero, String email, MySession session, String csrfToken) {
        return Api.mutation(session, csrfToken, () -> service().update(id, nom, prenom, dateNaissance, numero, email), 200);
    }

    @WebApiRest @UrlMapping(value = "/delete", method = "POST")
    public HttpResponse delete(Integer id, MySession session, String csrfToken) {
        return Api.mutation(session, csrfToken, () -> service().delete(id) ? Boolean.TRUE : null, 200);
    }
}
