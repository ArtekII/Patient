package patient.controller;

import autumn.annotation.Auth;
import autumn.annotation.Controller;
import autumn.annotation.UrlMapping;
import autumn.mapping.HttpResponse;
import autumn.mapping.ModelAndView;
import autumn.mapping.MySession;

@Controller
public final class ViewController {
    @UrlMapping
    public HttpResponse home() { return login(); }

    @UrlMapping(value = "/login")
    public HttpResponse login() {
        return new HttpResponse(new ModelAndView("login")).header("Cache-Control", "no-store");
    }

    @UrlMapping(value = "/patients")
    public HttpResponse patients(MySession session) {
        // Redirect browser navigation to the login view; API routes use @Auth.
        if (session.getAttribute(Auth.USER_ATTRIBUTE) == null) return HttpResponse.redirect("login");
        if (!"ADMIN".equals(session.getAttribute(Auth.ROLE_ATTRIBUTE))) {
            ModelAndView view = new ModelAndView("login");
            view.addAttribute("accessDenied", true);
            return new HttpResponse(view).status(403).header("Cache-Control", "no-store");
        }
        return new HttpResponse(new ModelAndView("patients")).header("Cache-Control", "no-store");
    }
}
