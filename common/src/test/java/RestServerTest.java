import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Builder-made REST server: routing, path variables, errors. */
class RestServerTest 
{

    record Greeting(String name) { }

    private RestServer server;
    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    void start() 
    {
        server = RestServer.builder(0)
                .get("/items/{id}", req -> Response.ok(Map.of("id", req.pathInt("id"), "q", String.valueOf(req.query("q")))))
                .post("/greet", req -> Response.created(Map.of("hello", req.body(Greeting.class).name())))
                .get("/teapot", req -> { throw new ApiException(418, "I'm a teapot"); })
                .get("/boom", req -> { throw new IllegalStateException("bug"); })
                .delete("/items/{id}", req -> Response.noContent())
                .resource("/page", "/static/hello.html", "text/html; charset=utf-8")
                .start();
    }

    @AfterEach
    void stop() 
    {
        server.close();
    }

    private HttpResponse<String> call(String method, String path, String body) throws Exception 
    {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + path));
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void matchesPathVariablesAndQuery() throws Exception 
    {
        HttpResponse<String> r = call("GET", "/items/42?q=hello%20world", null);
        assertEquals(200, r.statusCode());
        var json = Json.MAPPER.readTree(r.body());
        assertEquals(42, json.get("id").asInt());
        assertEquals("hello world", json.get("q").asText());
    }

    @Test
    void parsesJsonBodies() throws Exception 
    {
        HttpResponse<String> r = call("POST", "/greet", "{\"name\":\"Ana\"}");
        assertEquals(201, r.statusCode());
        assertEquals("{\"hello\":\"Ana\"}", r.body());
        assertEquals(400, call("POST", "/greet", "not json").statusCode());
        assertEquals(400, call("POST", "/greet", null).statusCode());
    }

    @Test
    void mapsErrorsToStatusCodes() throws Exception 
    {
        assertEquals(400, call("GET", "/items/abc", null).statusCode());
        assertEquals(404, call("GET", "/nothing", null).statusCode());
        assertEquals(405, call("POST", "/items/1", "{}").statusCode());
        HttpResponse<String> teapot = call("GET", "/teapot", null);
        assertEquals(418, teapot.statusCode());
        assertEquals("{\"error\":\"I'm a teapot\"}", teapot.body());
        assertEquals(500, call("GET", "/boom", null).statusCode());
        assertEquals(204, call("DELETE", "/items/1", null).statusCode());
        assertEquals(200, call("GET", "/health", null).statusCode());
    }

    @Test
    void allowsBrowserCallsFromOtherOrigins() throws Exception 
    {
        HttpResponse<String> preflight = call("OPTIONS", "/greet", null);
        assertEquals(204, preflight.statusCode());
        assertEquals("*", preflight.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
        assertEquals("*", call("GET", "/items/1", null).headers().firstValue("Access-Control-Allow-Origin").orElse(""));
    }

    @Test
    void servesClasspathFilesWithTheirContentType() throws Exception 
    {
        HttpResponse<String> page = call("GET", "/page", null);
        assertEquals(200, page.statusCode());
        assertEquals("text/html; charset=utf-8", page.headers().firstValue("Content-Type").orElse(""));
        assertEquals("<h1>hello</h1>", page.body().trim());
    }
}
