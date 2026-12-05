package live.curricula.web.pages;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
final class SiteModel {
    @ModelAttribute("planningEnabled")
    boolean planningEnabled(@Value("${curricula.planning-enabled:false}") boolean enabled) { return enabled; }
    @ModelAttribute("navSection")
    String navSection(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (path.equals("/")) return "home";
        if (path.startsWith("/formal/") || path.startsWith("/evidence") || path.endsWith("/evidence")) return "evidence";
        if (path.startsWith("/graph") || path.endsWith("/graph")) return "atlas";
        if (path.startsWith("/search") || path.startsWith("/concepts/")) return "concepts";
        if ((path.startsWith("/teach") || path.startsWith("/planner"))) return "planning";
        if (path.equals("/about") || path.equals("/privacy") || path.equals("/contact")) return path.substring(1);
        return "";
    }

    @ModelAttribute("signedIn")
    boolean signedIn(HttpServletRequest request) { return request.getUserPrincipal() != null; }
}
