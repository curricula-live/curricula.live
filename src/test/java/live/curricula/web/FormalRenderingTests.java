package live.curricula.web;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import live.curricula.web.catalog.CatalogClient;
import live.curricula.web.catalog.FormalKnowledge;
import live.curricula.web.catalog.FormalKnowledge.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
class FormalRenderingTests {
    @LocalServerPort int port;
    @MockitoBean CatalogClient api;
    private static final String CONCEPT="https://curricula.live/id/formal-sciences/concept/example";
    private static final String REV="https://curricula.live/id/formal-sciences/formal/test/revision/abcdef/declaration/example";
    private static final Publication P=new Publication("canonical","generation","projection");
    private static final Publication OTHER=new Publication("different","generation","projection");
    private static final JsonMapper JSON=JsonMapper.builder().build();
    private final HttpClient http=HttpClient.newHttpClient();
    private String enc(String s){return URLEncoder.encode(s,StandardCharsets.UTF_8);}
    private HttpResponse<String> get(String path,boolean hx)throws Exception{
        return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path))
            .header("HX-Request",String.valueOf(hx)).GET().build(),HttpResponse.BodyHandlers.ofString());
    }
    private String evidence(){return "/formal/evidence?concept="+enc(CONCEPT);}
    private String declaration(){return "/formal/declaration?revision="+enc(REV);}
    @Test void distinctScopedAbsenceAndUnavailable()throws Exception{
        when(api.formalSummary(CONCEPT)).thenReturn(new Scoped<>("reviewed-evidence-only",P,
                new Summary("NO_REVIEWED_EVIDENCE",CONCEPT,0,0,List.of())));
        var result=get(evidence(),true);
        assertEquals(200,result.statusCode());
        assertTrue(result.body().contains("does not establish that no formalization exists elsewhere"));
        assertFalse(result.body().contains("<html"));
        when(api.formalSummary(CONCEPT)).thenReturn(null);
        assertTrue(get(evidence(),false).body().contains("temporarily unavailable"));
        when(api.formalSummary(CONCEPT)).thenReturn(new Scoped<>("reviewed-evidence-only",P,
                new Summary("INCOMPATIBLE_PUBLICATION",CONCEPT,0,0,List.of())));
        assertTrue(get(evidence(),false).body().contains("incompatible with the active canonical publication"));
    }
    @Test void rejectsMixedPublicationAndInvalidIdentifiers()throws Exception{
        when(api.formalSummary(CONCEPT)).thenReturn(new Scoped<>("reviewed-evidence-only",P,
                new Summary("AVAILABLE",CONCEPT,1,1,List.of("Lean 4"))));
        when(api.formalEvidence(CONCEPT,0)).thenReturn(new Scoped<>("reviewed-evidence-only",OTHER,
                new Page<>("AVAILABLE",List.of(),0,1)));
        assertTrue(get(evidence(),true).body().contains("incompatible with the active canonical publication"));
        assertEquals(400,get("/formal/evidence?concept=file:///etc/passwd",false).statusCode());
        assertEquals(400,get("/formal/declaration?revision=https://evil.invalid/foo",false).statusCode());
        assertEquals(400,get(evidence()+"&offset=10001",false).statusCode());
    }
    @Test void reviewedStatementEscapedAndNullableMetadata()throws Exception{
        var data=JSON.readTree("""
                {"name":"example","elaborated_type":"<script>alert(1)</script>",
                "direct_admission":true,"mathematical_status":"source-reported-open",
                "source_url":"javascript:alert(1)"}
                """);
        when(api.formalDeclaration(REV)).thenReturn(new Scoped<>("reviewed-evidence-only",P,new DeclarationResult("AVAILABLE",data)));
        when(api.formalDependencies(REV,0)).thenReturn(new Scoped<>("reviewed-evidence-only",P,new Page<>("AVAILABLE",List.of(),0,0)));
        var result=get(declaration(),false);
        assertEquals(200,result.statusCode());
        assertTrue(result.body().contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertFalse(result.body().contains("href=\"javascript:"));
        assertTrue(result.body().contains("Not recorded"));
        assertTrue(result.body().contains("source-reported-open"));
        assertTrue(result.body().contains("does not establish that the mathematical conjecture is solved"));
    }
    @Test void nativeFallbackDoesNotInventReviewOrGlobalAbsence()throws Exception{
        when(api.formalDeclaration(REV)).thenReturn(new Scoped<>("reviewed-evidence-only",P,new DeclarationResult("NOT_IN_PROJECTION",null)));
        assertTrue(get(declaration(),false).body().contains("outside the reviewed projection"));
        when(api.nativeDeclaration(REV)).thenReturn(new NativeResult("selected-local-shards-only","generation","NOT_IN_SELECTED_SHARDS",null,null));
        assertTrue(get(declaration()+"&nativeLookup=true",false).body().contains("global availability is unknown"));
        var data=JSON.readTree("{\"name\":\"native\",\"elaborated_type\":\"Nat\"}");
        when(api.nativeDeclaration(REV)).thenReturn(new NativeResult("selected-local-shards-only","generation","FOUND_NATIVE_DECLARATION",false,data));
        assertTrue(get(declaration()+"&nativeLookup=true",false).body().contains("no reviewed concept alignment"));
        when(api.nativeDeclaration(REV)).thenReturn(new NativeResult("selected-local-shards-only","other","FOUND_NATIVE_DECLARATION",false,data));
        assertTrue(get(declaration()+"&nativeLookup=true",false).body().contains("incompatible with the active canonical publication"));
    }
}
