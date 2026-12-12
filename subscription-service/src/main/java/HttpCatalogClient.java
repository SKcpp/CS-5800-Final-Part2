import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

import com.fasterxml.jackson.databind.JsonNode;

/** Calls catalog-service's REST API: GET /shows/{id}. */
public final class HttpCatalogClient implements CatalogClient 
{

    private final String baseUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public HttpCatalogClient(String baseUrl) 
    {
        this.baseUrl = baseUrl;
    }

    @Override
    public Optional<String> showName(int showId) 
    {
        HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/shows/" + showId))
                .timeout(Duration.ofSeconds(5)).GET().build();
        try 
        {
            HttpResponse<byte[]> res = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() == 404) return Optional.empty();
            if (res.statusCode() != 200) throw new CatalogUnavailableException("Catalog returned " + res.statusCode());
            JsonNode show = Json.MAPPER.readTree(res.body());
            return Optional.of(show.get("name").asText());
        } 
        catch (IOException e) 
        {
            throw new CatalogUnavailableException("Catalog unreachable: " + e.getMessage());
        } 
        catch (InterruptedException e) 
        {
            Thread.currentThread().interrupt();
            throw new CatalogUnavailableException("Interrupted");
        }
    }
}
