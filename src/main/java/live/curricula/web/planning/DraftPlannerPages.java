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
    @GetMapping("/planner") public String planner(){return "planner";}
    @GetMapping("/planner/catalog") @ResponseBody
    public List<ConceptSummary> search(@RequestParam String q) {
        if(q.isBlank() || q.length()>160) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        try {
            var results=catalog.search(q.trim());
            return results==null || results.concepts()==null?List.of():results.concepts().stream().limit(100).toList();
        } catch(RestClientException ex) {throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);}
    }
    @GetMapping("/planner/neighborhood") @ResponseBody
    public Neighborhood neighborhood(@RequestParam String slug) {
        if(slug.isBlank() || slug.length()>200) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        try {return catalog.neighborhood(slug,1,"asserted","all","","");}
        catch(RestClientException ex){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);}
    }
    @PostMapping("/planner/generate") @ResponseBody
    public DraftScheduler.Result generate(@RequestBody DraftScheduler.Request request){
        try {return DraftScheduler.generate(request);}
        catch(IllegalArgumentException ex){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,ex.getMessage());}
    }
}
