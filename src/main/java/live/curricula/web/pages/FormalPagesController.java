package live.curricula.web.pages;

import java.util.List;
import jakarta.servlet.http.HttpServletResponse;
import live.curricula.web.catalog.CatalogClient;
import live.curricula.web.catalog.FormalKnowledge;
import live.curricula.web.catalog.FormalKnowledge.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Controller
public class FormalPagesController {
    private static final String BASE="https://curricula.live/id/formal-sciences/concept/";
    private final CatalogClient client;
    public FormalPagesController(CatalogClient client){this.client=client;}
    private static void offset(int offset){
        if(offset<0||offset>10000)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid page offset");
    }
    private static void concept(String concept){
        if(!concept.startsWith(BASE)||concept.length()>2048||!concept.substring(BASE.length()).matches("[a-z0-9][-a-z0-9]*"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Expected a Formal Sciences concept IRI");
    }
    private static void revision(String revision){
        if(!FormalKnowledge.validRevision(revision))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Expected an exact formal declaration revision IRI");
    }
    private static boolean same(Publication a,Publication b){return a!=null&&a.equals(b);}
    private static void state(Model model,String availability){
        model.addAttribute("availability",availability);
        model.addAttribute("message",FormalKnowledge.message(availability));
    }
    @GetMapping("/formal/evidence")
    public String evidence(@RequestParam String concept,@RequestParam(defaultValue="0") int offset,
                           @RequestHeader(value="HX-Request",defaultValue="false") boolean fragment,Model model,HttpServletResponse response){
        response.addHeader("Vary","HX-Request");
        concept(concept);offset(offset);
        model.addAttribute("conceptIri",concept);
        model.addAttribute("rows",List.of());
        model.addAttribute("offset",offset);model.addAttribute("total",0);
        var summary=client.formalSummary(concept);
        if(summary==null||summary.result()==null)state(model,"FORMAL_UNAVAILABLE");
        else {
            var value=summary.result();
            state(model,value.availability());
            model.addAttribute("summary",value);
            if("AVAILABLE".equals(value.availability())){
                var page=client.formalEvidence(concept,offset);
                if(page==null||page.result()==null)state(model,"FORMAL_UNAVAILABLE");
                else if(!"AVAILABLE".equals(page.result().availability()))state(model,page.result().availability());
                else if(!same(summary.projection(),page.projection()))state(model,"INCOMPATIBLE_PUBLICATION");
                else {
                    model.addAttribute("rows",page.result().items());
                    model.addAttribute("total",page.result().total());
                    model.addAttribute("projection",page.projection());
                }
            }
        }
        return fragment?"fragments/formal :: evidence":"formal-evidence";
    }
    @GetMapping("/formal/declaration")
    public String declaration(@RequestParam String revision,@RequestParam(defaultValue="false") boolean nativeLookup,
                              @RequestParam(defaultValue="0") int offset,Model model){
        revision(revision);offset(offset);
        model.addAttribute("revision",revision);model.addAttribute("nativeLookup",nativeLookup);
        model.addAttribute("dependencies",List.of());model.addAttribute("dependencyTotal",0);
        model.addAttribute("offset",offset);
        var reviewed=client.formalDeclaration(revision);
        if(reviewed==null||reviewed.result()==null){state(model,"FORMAL_UNAVAILABLE");return "formal-declaration";}
        var result=reviewed.result();
        state(model,result.availability());
        if("AVAILABLE".equals(result.availability())&&result.declaration()!=null){
            model.addAttribute("declaration",result.declaration());
            model.addAttribute("sourceUrl",FormalKnowledge.sourceUrl(result.declaration()));
            model.addAttribute("projection",reviewed.projection());
            var deps=client.formalDependencies(revision,offset);
            if(deps==null||deps.result()==null)model.addAttribute("dependencyMessage",FormalKnowledge.message("FORMAL_UNAVAILABLE"));
            else if(!"AVAILABLE".equals(deps.result().availability()))
                model.addAttribute("dependencyMessage",FormalKnowledge.message(deps.result().availability()));
            else if(!same(reviewed.projection(),deps.projection()))
                model.addAttribute("dependencyMessage",FormalKnowledge.message("INCOMPATIBLE_PUBLICATION"));
            else {
                model.addAttribute("dependencies",deps.result().items());
                model.addAttribute("dependencyTotal",deps.result().total());
            }
        } else if(nativeLookup && "NOT_IN_PROJECTION".equals(result.availability())){
            model.addAttribute("outsideProjection",true);
            var nativeResult=client.nativeDeclaration(revision);
            if(nativeResult==null)state(model,"FORMAL_UNAVAILABLE");
            else if("FOUND_NATIVE_DECLARATION".equals(nativeResult.availability())&&nativeResult.declaration()!=null){
                if(reviewed.projection()==null||!java.util.Objects.equals(reviewed.projection().corpusGeneration(),nativeResult.corpusGeneration())){
                    state(model,"INCOMPATIBLE_PUBLICATION");
                }else {
                    state(model,nativeResult.availability());model.addAttribute("nativeOnly",true);
                    model.addAttribute("declaration",nativeResult.declaration());
                    model.addAttribute("sourceUrl",FormalKnowledge.sourceUrl(nativeResult.declaration()));
                    model.addAttribute("corpusGeneration",nativeResult.corpusGeneration());
                }
            }else state(model,nativeResult.availability());
        }
        return "formal-declaration";
    }
}
