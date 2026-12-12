import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.type.TypeReference;

/**
 * ADAPTER pattern.
 * TVmaze (https://www.tvmaze.com/api) is a free, open public API with its own JSON shape: the network may
 * be in "network" or "webChannel", summaries contain HTML, airstamps have offsets, and search results
 * are wrapped in {score, show}. This class adapts that interface to our {@link ShowProvider} port and
 * our own {@link ShowInfo}/{@link EpisodeInfo} records, so no other class knows TVmaze exists.
 * Swapping to another provider (e.g. TMDB) means writing another adapter.
 */
public final class TvMazeShowProvider implements ShowProvider 
{

    // ---- TVmaze's JSON, only the fields we use
    @JsonIgnoreProperties(ignoreUnknown = true)
    record TvMazeSearchResult(TvMazeShow show) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TvMazeShow(int id, String name, List<String> genres, String status, String premiered,
                      Named network, Named webChannel, String summary, Image image) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Named(String name) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Image(String medium) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TvMazeEpisode(int id, int season, Integer number, String name, String airdate, String airstamp) { }

    private final String baseUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public TvMazeShowProvider(String baseUrl) 
    {
        this.baseUrl = baseUrl;
    }

    @Override
    public List<ShowInfo> search(String query) 
    {
        String path = "/search/shows?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
        List<TvMazeSearchResult> results = get(path, new TypeReference<List<TvMazeSearchResult>>() { })
                .orElse(List.of());
        return results.stream().map(r -> toShow(r.show())).toList();
    }

    @Override
    public Optional<ShowInfo> show(int id) 
    {
        return get("/shows/" + id, new TypeReference<TvMazeShow>() { }).map(TvMazeShowProvider::toShow);
    }

    @Override
    public Optional<List<EpisodeInfo>> episodes(int showId) 
    {
        return get("/shows/" + showId + "/episodes", new TypeReference<List<TvMazeEpisode>>() { })
                .map(list -> list.stream().map(TvMazeShowProvider::toEpisode).toList());
    }

    // ---- the adaptation itself

    static ShowInfo toShow(TvMazeShow s) 
    {
        String network = s.network() != null ? s.network().name()
                : s.webChannel() != null ? s.webChannel().name() : null;
        String summary = s.summary() == null ? "" : s.summary().replaceAll("<[^>]*>", "").trim();
        String image = s.image() == null ? null : s.image().medium();
        return new ShowInfo(s.id(), s.name(), s.genres(), s.status(), s.premiered(), network, summary, image);
    }

    static EpisodeInfo toEpisode(TvMazeEpisode e) 
    {
        String stamp = e.airstamp() == null || e.airstamp().isBlank()
                ? null : OffsetDateTime.parse(e.airstamp()).toInstant().toString();
        return new EpisodeInfo(e.id(), e.season(), e.number() == null ? 0 : e.number(), e.name(), e.airdate(), stamp);
    }

    /** GET and parse; empty on 404; ProviderUnavailableException on anything else that is not 200. */
    private <T> Optional<T> get(String pathAndQuery, TypeReference<T> type) 
    {
        HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + pathAndQuery))
                .timeout(Duration.ofSeconds(10)).GET().build();
        try 
        {
            HttpResponse<byte[]> res = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() == 404)
            {
                return Optional.empty();
            }
            if (res.statusCode() != 200) 
            {
                throw new ProviderUnavailableException("TVmaze returned " + res.statusCode(), null);
            }
            return Optional.of(Json.MAPPER.readValue(res.body(), type));
        } 
        catch (IOException e) 
        {
            throw new ProviderUnavailableException("TVmaze request failed: " + e.getMessage(), e);
        } 
        catch (InterruptedException e) 
        {
            Thread.currentThread().interrupt();
            throw new ProviderUnavailableException("Interrupted", e);
        }
    }
}
