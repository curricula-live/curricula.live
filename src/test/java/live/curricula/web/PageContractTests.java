package live.curricula.web;
import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "curricula.api.base-url=http://127.0.0.1:1")
class PageContractTests {
 @LocalServerPort int port;
 private final HttpClient client=HttpClient.newHttpClient();
 private HttpResponse<String> get(String path) throws Exception {
  return client.send(HttpRequest.newBuilder(URI.create("http://localhost:"+port+path)).GET().build(),HttpResponse.BodyHandlers.ofString());
 }
 @Test void homepage() throws Exception {var r=get("/");assertEquals(200,r.statusCode());assertTrue(r.body().contains("id=\"hero-search-word\""));assertTrue(r.body().contains(">Review concepts</a>,"));assertTrue(r.body().contains(">plan lessons</a>."));assertTrue(r.body().contains("brand-mark.svg"));assertTrue(r.body().contains("home-suggestions"));assertFalse(r.body().contains("binary numbers"));assertEquals("[]",get("/concept-suggestions").body());}
 @Test void randomConceptFallback() throws Exception {
   var r=get("/random-concept");assertEquals(302,r.statusCode());
   assertEquals("/search?category=concepts",r.headers().firstValue("location").orElseThrow());
   assertEquals("no-store",r.headers().firstValue("cache-control").orElseThrow());
 }
 @Test void about() throws Exception {assertEquals(200,get("/about").statusCode());}
 @Test void searchPage() throws Exception {var r=get("/search");assertEquals(200,r.statusCode());assertTrue(r.body().contains("hx-get="));}
 @Test void htmxErrorIsShownWithoutFabricatedConcepts() throws Exception {
   var r=get("/search/results?q=binary");
   assertEquals(200,r.statusCode());
   assertTrue(r.body().contains("Concept search is temporarily unavailable"));
 }
 @Test void conceptWithoutBackendReturnsUnavailable() throws Exception {
   var r=get("/concepts/binary-search");
   assertEquals(503,r.statusCode());
   assertTrue(r.body().contains("temporarily unavailable"));
 }
 @Test void sharedChromeAndStandaloneUtilityPages() throws Exception {
   for (String path : new String[]{"/", "/search", "/graph", "/evidence", "/about", "/privacy", "/contact"}) {
     var response = get(path);
     assertTrue(response.statusCode() == 200 || response.statusCode() == 503, path);
     String html = response.body();
     assertEquals(1, html.split("<header class=\"site-header\"", -1).length - 1, path);
     assertEquals(1, html.split("<footer class=\"site-footer\"", -1).length - 1, path);
     assertTrue(html.contains("data-planner-toggle"), path);
     assertTrue(html.contains("workspace-count"), path);
     assertFalse(html.contains("id=\"account-dialog\""), path);
     assertTrue(html.contains("/js/site-dialogs.js"), path);
     for (String utility : new String[]{"about", "privacy", "contact"}) {
       assertTrue(html.contains("href=\"/" + utility + "\""), path);
       assertEquals(!path.equals("/" + utility), html.contains("id=\"" + utility + "-dialog\""), path);
     }
     assertFalse(html.contains("/oauth2/authorization/"), path);
   }
   assertTrue(get("/search").body().contains("id=\"navbar-query\""));
   assertFalse(get("/").body().contains("id=\"navbar-query\""));
   assertTrue(get("/graph").body().contains("Knowledge sources"));
 }
}
