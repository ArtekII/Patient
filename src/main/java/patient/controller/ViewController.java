package patient.controller;

import autumn.annotation.Auth;
import autumn.annotation.Controller;
import autumn.annotation.UrlMapping;
import autumn.mapping.HttpResponse;
import autumn.mapping.ModelAndView;
import autumn.mapping.MySession;
import patient.config.PatientFilesConfig;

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
        ModelAndView view = new ModelAndView("patients");
        String cdnUrl = PatientFilesConfig.load().filesBaseUrl().toASCIIString();
        // URI validation excludes HTML delimiters; escape ampersands for the attribute.
        view.addAttribute("qrCodeBaseUrl", cdnUrl.replace("&", "&amp;"));
        return new HttpResponse(view).header("Cache-Control", "no-store");
    }
}
