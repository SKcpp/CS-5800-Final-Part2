import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.function.Predicate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Minimal JSON-over-HTTP client for the tests, plus a helper to wait for asynchronous results. */
public final class Http 
{

    public record Response(int status, JsonNode body) { }

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    private Http() { }

    public static Response get(String url) 
    {
        return send(HttpRequest.newBuilder(URI.create(url)).GET());
    }

    public static Response post(String url, String json) 
    {
        return send(HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)));
    }

    public static Response delete(String url) 
    {
        return send(HttpRequest.newBuilder(URI.create(url)).DELETE());
    }

    private static Response send(HttpRequest.Builder builder) 
    {
        try 
        {
            HttpResponse<String> res = CLIENT.send(builder.timeout(Duration.ofSeconds(10)).build(),
                    HttpResponse.BodyHandlers.ofString());
            JsonNode body = res.body() == null || res.body().isBlank() ? null : MAPPER.readTree(res.body());
            return new Response(res.statusCode(), body);
        } 
        catch (IOException e) 
        {
            throw new IllegalStateException(e);
        } 
        catch (InterruptedException e) 
        {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** Polls GET url until the body satisfies the condition (messages travel asynchronously). */
    public static JsonNode await(String url, Predicate<JsonNode> condition) 
    {
        long deadline = System.currentTimeMillis() + 10_000;
        JsonNode last = null;
        while (System.currentTimeMillis() < deadline) 
        {
            Response r = get(url);
            last = r.body();
            if (r.status() == 200 && condition.test(last))
            {
                return last;
            }
            try 
            {
                Thread.sleep(50);
            } 
            catch (InterruptedException e) 
            {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new AssertionError("Timed out waiting on " + url + "; last body: " + last);
    }

    /** Waits a little and checks that nothing more arrived (for "no notification" checks). */
    public static JsonNode settle(String url) 
    {
        try 
        {
            Thread.sleep(500);
        } 
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return get(url).body();
    }
}
