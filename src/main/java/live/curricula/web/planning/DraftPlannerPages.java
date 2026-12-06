package live.curricula.web.planning;

import live.curricula.web.catalog.CatalogClient;
import live.curricula.web.catalog.ConceptSummary;
import live.curricula.web.catalog.Neighborhood;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Controller
public final class DraftPlannerPages {
    private final CatalogClient catalog;
    public DraftPlannerPages(CatalogClient catalog) {this.catalog=catalog;}
    @GetMapping("/planner")
    public String planner(@RequestParam(defaultValue = "false") boolean embedded, org.springframework.ui.Model model) {
        model.addAttribute("embedded", embedded);
        return "planner";
    }
    @GetMapping("/planner/catalog") @ResponseBody
    public List<ConceptSummary> search(@RequestParam String q) {
        if(q.isBlank() || q.length()>160) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        try {
            var results=catalog.search(q.trim());
            return results==null || results.concepts()==null?List.of():results.concepts().stream().limit(100).toList();
        } catch(RestClientException ex) {throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);}
    }
    public record StarterConcept(ConceptSummary concept, live.curricula.web.catalog.EducationContext education) {}
    @GetMapping("/planner/starter-concept") @ResponseBody
    public StarterConcept starterConcept(@RequestParam String slug) {
        if (!slug.matches("[a-z0-9][-a-z0-9]{0,127}")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        try {
            var concept = catalog.concept(slug);
            if (concept == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            live.curricula.web.catalog.EducationContext education = null;
            try { education = catalog.education(concept.iri()); }
            catch (RestClientException unavailable) { /* optional recorded context */ }
            return new StarterConcept(concept, education != null && education.available() && concept.iri().equals(education.conceptIri()) ? education : null);
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        } catch (RestClientException ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE); }
    }

    public record LessonContext(live.curricula.web.catalog.EducationContext education,
                                live.curricula.web.catalog.LearningResources.Page resources) {}
    @GetMapping("/planner/lesson-context") @ResponseBody
    public LessonContext lessonContext(@RequestParam String slug) {
        var starter = starterConcept(slug);
        live.curricula.web.catalog.LearningResources.Page resources = null;
        try {
            var page = catalog.learningResources(starter.concept().iri(), "", "", 0);
            if (page != null && !page.preview()) resources = page;
        } catch (RestClientException unavailable) { /* optional qualified snapshot */ }
        return new LessonContext(starter.education(), resources);
    }

    @GetMapping("/planner/neighborhood") @ResponseBody
    public Neighborhood neighborhood(@RequestParam String slug) {
        if(slug.isBlank() || slug.length()>200) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        try {return catalog.neighborhood(slug,1,"asserted","all","","");}
        catch(RestClientException ex){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);}
    }
    @PostMapping(value="/planner/pdf", produces="application/pdf")
    @ResponseBody
    public org.springframework.http.ResponseEntity<byte[]> pdf(@RequestBody TeachingPlanPdf.Plan plan) {
        try {
            return org.springframework.http.ResponseEntity.ok()
                    .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
                    .header("Content-Disposition", "attachment; filename=teaching-plan.pdf")
                    .header("Cache-Control", "no-store")
                    .body(TeachingPlanPdf.render(plan));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (java.io.IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "PDF generation failed");
        }
    }
    @PostMapping(value="/planner/annual-pdf", produces="application/pdf")
    @ResponseBody
    public org.springframework.http.ResponseEntity<byte[]> annualPdf(@RequestBody TeachingPlanPdf.AnnualPlan plan) {
        try {
            return org.springframework.http.ResponseEntity.ok()
                    .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
                    .header("Content-Disposition", "attachment; filename=annual-teaching-plan.pdf")
                    .header("Cache-Control", "no-store")
                    .body(TeachingPlanPdf.renderAnnual(plan));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        } catch (java.io.IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "PDF generation failed");
        }
    }

    @PostMapping("/planner/generate") @ResponseBody
    public DraftScheduler.Result generate(@RequestBody DraftScheduler.Request request){
        try {return DraftScheduler.generate(request);}
        catch(IllegalArgumentException ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,ex.getMessage());}
    }
}
