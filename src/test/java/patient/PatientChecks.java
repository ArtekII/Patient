package patient;

import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import autumn.binding.BindingException;
import autumn.mapping.*;
import autumn.utils.MethodScanner;
import jakarta.servlet.http.*;
import org.springframework.jdbc.core.*;
import patient.dao.PatientDao;
import patient.security.Passwords;
import patient.security.Csrf;
import patient.controller.AuthController;
import patient.controller.PatientController;
import autumn.annotation.Auth;
import autumn.servlet.FrontControllerServlet;
import patient.service.PatientService;

/** Standalone checks; no database or application server required. */
public class PatientChecks {
    static void check(boolean condition) { if (!condition) throw new AssertionError(); }
    static class RecordingJdbc extends JdbcTemplate {
        String sql;
        Object[] args;
        List<?> rows = List.of();
        @Override public <T> List<T> query(String sql, RowMapper<T> mapper) {
            return query(sql, mapper, new Object[0]);
        }
        @SuppressWarnings("unchecked")
        @Override public <T> List<T> query(String sql, RowMapper<T> mapper, Object... args) {
            this.sql = sql; this.args = args; return (List<T>) rows;
        }
        @Override public <T> T queryForObject(String sql, RowMapper<T> mapper, Object... args) {
            this.sql = sql; this.args = args; return null;
        }
        @Override public int update(String sql, Object... args) {
            this.sql = sql; this.args = args; return 0;
        }
    }
    @SuppressWarnings("unchecked")
    static <T> T proxy(Class<T> type, java.lang.reflect.InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }
    public static void main(String[] args) throws Exception {
        Map<UrlKey, Mapping> routes = new HashMap<>();
        MethodScanner.findMappings("patient.controller", new ArrayList<>(), routes);
        check(routes.size() == 11);
        RecordingJdbc jdbc = new RecordingJdbc();
        PatientDao dao = new PatientDao(jdbc);
        dao.findAll(); check(jdbc.sql.contains("role = 'PATIENT'"));
        dao.findById(7); check(jdbc.sql.contains("role = 'PATIENT'") && jdbc.args[0].equals(7));
        dao.update(7, "A", "B", null, null, "a@example.com");
        check(jdbc.sql.contains("role = 'PATIENT'") && !jdbc.sql.contains("mot_de_passe_hash"));
        dao.delete(7); check(jdbc.sql.contains("role = 'PATIENT'"));
        PatientService service = new PatientService(dao);
        try { service.delete(-1); throw new AssertionError(); } catch (BindingException expected) {}
        try { service.create("A", "B", null, null, "bad", "long-password"); throw new AssertionError(); }
        catch (BindingException expected) {}
        service.create("A", "B", "2000-01-01", null, "a@example.com", "long-password");
        check(jdbc.sql.contains("'PATIENT'") && jdbc.args[5].toString().startsWith("pbkdf2-sha256$600000$"));
        check(!jdbc.args[5].equals("long-password"));

        String hash = Passwords.hash("long-password");
        check(Passwords.verify("long-password", hash));
        check(!Passwords.verify("wrong-password", hash));
        check(!Passwords.verify("long-password", "malformed"));
        var account = new patient.dao.AccountDao.Account(42, "ADMIN", hash);
        jdbc.rows = List.of(account);
        var authService = new patient.service.AuthService(new patient.dao.AccountDao(jdbc));
        check(authService.authenticate(" admin@example.com ", "long-password").equals(account));
        check(jdbc.args[0].equals("admin@example.com") && jdbc.sql.contains("email = ?"));
        check(authService.authenticate("admin@example.com", "wrong-password") == null);
        jdbc.rows = List.of();
        check(authService.authenticate("unknown@example.com", "long-password") == null);

        Map<String,Object> sessionData = new HashMap<>();
        AtomicBoolean invalidated = new AtomicBoolean();
        HttpSession session = proxy(HttpSession.class, (o,m,a) -> {
            if (m.getName().equals("getAttribute")) return sessionData.get(a[0]);
            if (m.getName().equals("setAttribute")) sessionData.put((String)a[0],a[1]);
            if (m.getName().equals("invalidate")) { invalidated.set(true); sessionData.clear(); }
            return null;
        });
        int[] rotations = {0};
        HttpServletRequest request = proxy(HttpServletRequest.class, (o,m,a) -> switch(m.getName()) {
            case "getSession" -> session;
            case "changeSessionId" -> "rotated-" + ++rotations[0];
            default -> null;
        });
        MySession autumnSession = new MySession(request);
        var views = new patient.controller.ViewController();
        check(((ModelAndView) views.login().getBody()).getUrl().equals("login"));
        check(views.patients(autumnSession).isRedirect());
        String token = Csrf.issue(autumnSession);
        check(Csrf.valid(autumnSession, token));
        check(!Csrf.valid(autumnSession, "wrong"));
        var checkAccess = FrontControllerServlet.class.getDeclaredMethod("checkAccess", Auth.class, HttpServletRequest.class);
        checkAccess.setAccessible(true);
        FrontControllerServlet servlet = new FrontControllerServlet();
        Auth auth = PatientController.class.getAnnotation(Auth.class);
        check((int)checkAccess.invoke(servlet, auth, request) == 401);
        autumnSession.setAttribute(Auth.USER_ATTRIBUTE, 1);
        check(rotations[0] == 1);
        autumnSession.setAttribute(Auth.ROLE_ATTRIBUTE, "PATIENT");
        check(((ModelAndView) views.patients(autumnSession).getBody()).getUrl().equals("login"));
        check((int)checkAccess.invoke(servlet, auth, request) == 403);
        autumnSession.setAttribute(Auth.ROLE_ATTRIBUTE, "ADMIN");
        check(((ModelAndView) views.patients(autumnSession).getBody()).getUrl().equals("patients"));
        check((int)checkAccess.invoke(servlet, auth, request) == 200);
        int[] status = {0};
        HttpServletResponse response = proxy(HttpServletResponse.class, (o,m,a) -> {
            if (m.getName().equals("setStatus")) status[0] = (int)a[0];
            return null;
        });
        // CSRF must fail before any database access.
        new PatientController().delete(1, autumnSession, "wrong").applyTo(response);
        check(status[0] == 403);
        AuthController controller = new AuthController();
        controller.login("admin@example.com", "password", "wrong", autumnSession).applyTo(response);
        check(status[0] == 403);
        controller.logout("wrong", autumnSession).applyTo(response);
        check(status[0] == 403 && !invalidated.get());
        controller.logout(token, autumnSession).applyTo(response);
        check(status[0] == 200 && invalidated.get());
        check((int)checkAccess.invoke(servlet, auth, request) == 401);
        System.out.println("Patient checks passed: routes, SQL scope, passwords, Autumn authorization, rotation, CSRF and logout.");
    }
}
