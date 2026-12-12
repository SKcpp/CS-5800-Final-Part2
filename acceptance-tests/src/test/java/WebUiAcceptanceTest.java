import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The web UI is served, and the services accept calls from it (another origin) through the browser. */
class WebUiAcceptanceTest 
{

    private ShowPulseSystem sys;
    private RestServer ui;
    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    void start() throws Exception 
    {
        sys = new ShowPulseSystem(false);
        ui = WebUi.start(0);
    }

    @AfterEach
    void stop() throws Exception 
    {
        ui.close();
        sys.close();
    }

    @Test
    @DisplayName("AT12 Web UI: the page is served and points at the three services")
    void pageIsServed() throws Exception 
    {
        HttpResponse<String> page = http.send(HttpRequest.newBuilder(
                URI.create("http://localhost:" + ui.port() + "/")).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, page.statusCode());
        assertTrue(page.headers().firstValue("Content-Type").orElse("").startsWith("text/html"));
        assertTrue(page.body().contains("<title>ShowPulse</title>"));
        assertTrue(page.body().contains(":8081") && page.body().contains(":8082") && page.body().contains(":8083"));
    }

    @Test
    @DisplayName("AT13 Web UI: browsers may call the APIs from the UI's origin, and users can be listed")
    void apisAcceptCrossOriginCallsAndListUsers() throws Exception 
    {
        HttpResponse<Void> preflight = http.send(HttpRequest.newBuilder(URI.create(sys.subscriptionUrl() + "/users"))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "http://localhost:8080")
                .header("Access-Control-Request-Method", "POST").build(), HttpResponse.BodyHandlers.discarding());
        assertEquals(204, preflight.statusCode());
        assertEquals("*", preflight.headers().firstValue("Access-Control-Allow-Origin").orElse(""));

        Http.post(sys.subscriptionUrl() + "/users", "{\"name\":\"Ana\"}");
        Http.post(sys.subscriptionUrl() + "/users", "{\"name\":\"Ben\"}");
        Http.Response list = Http.get(sys.subscriptionUrl() + "/users");
        assertEquals(200, list.status());
        assertEquals(2, list.body().size());
        assertEquals("Ben", list.body().get(1).get("name").asText());
    }
}
