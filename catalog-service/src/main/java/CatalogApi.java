import java.util.Comparator;
import java.util.Map;
import java.util.function.Function;

/**
 * REST endpoints of catalog-service. Handlers are one-liners that translate HTTP to calls on the
 * provider and tracker, and translate provider failures to 503.
 */
public final class CatalogApi 
{

    private final ShowProvider shows;
    private final EpisodeTracker tracker;
    private final TrackedShowRepository tracked;

    public CatalogApi(ShowProvider shows, EpisodeTracker tracker, TrackedShowRepository tracked) 
    {
        this.shows = shows;
        this.tracker = tracker;
        this.tracked = tracked;
    }

    public RestServer start(int port) 
    {
        return RestServer.builder(port)
                .get("/shows/search", guarded(this::search))
                .get("/shows/{id}", guarded(req -> Response.ok(shows.show(req.pathInt("id"))
                        .orElseThrow(() -> notFound(req)))))
                .get("/shows/{id}/episodes", guarded(req -> Response.ok(shows.episodes(req.pathInt("id"))
                        .orElseThrow(() -> notFound(req)))))
                .get("/tracked", req -> Response.ok(tracked.findAll().stream()
                        .sorted(Comparator.comparingInt(t -> t.showId()))
                        .map(t -> Map.of("showId", t.showId(), "name", t.name(), "announced", t.announcedCount()))
                        .toList()))
                .post("/admin/scan", req -> Response.ok(Map.of("published", tracker.scanAll())))
                .post("/admin/shows/{id}/replay-latest", guarded(req -> {
                    try {
                        return Response.ok(Map.of("published", tracker.replayLatest(req.pathInt("id"))));
                    } catch (IllegalArgumentException e) {
                        throw ApiException.notFound(e.getMessage());
                    }
                }))
                .start();
    }

    private Response search(Request req) 
    {
        String q = req.query("q");
        if (q == null || q.isBlank())
        {
            throw ApiException.badRequest("Query parameter q is required");
        }
        return Response.ok(shows.search(q));
    }

    private static ApiException notFound(Request req) 
    {
        return ApiException.notFound("Show " + req.pathParams().get("id") + " not found");
    }

    /** Turns "TVmaze is down" into HTTP 503 for any handler. */
    private static Function<Request, Response> guarded(Function<Request, Response> handler) 
    {
        return req -> {
            try 
            {
                return handler.apply(req);
            } 
            catch (ProviderUnavailableException e) 
            {
                throw ApiException.unavailable("TV data provider unavailable");
            }
        };
    }
}
