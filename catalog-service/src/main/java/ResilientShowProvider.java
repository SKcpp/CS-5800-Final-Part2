import java.util.List;
import java.util.Optional;

/**
 * DECORATOR pattern.
 * Same interface as the provider it wraps; adds one responsibility around every call: the call runs
 * through a {@link CircuitBreaker}. Stacked in CatalogService as
 * Caching(Proxy) -> Resilient(Decorator) -> TvMaze(Adapter).
 */
public final class ResilientShowProvider implements ShowProvider 
{

    private final ShowProvider delegate;
    private final CircuitBreaker breaker;

    public ResilientShowProvider(ShowProvider delegate, CircuitBreaker breaker) 
    {
        this.delegate = delegate;
        this.breaker = breaker;
    }

    @Override
    public List<ShowInfo> search(String query) 
    {
        return breaker.call(() -> delegate.search(query));
    }

    @Override
    public Optional<ShowInfo> show(int id) 
    {
        return breaker.call(() -> delegate.show(id));
    }

    @Override
    public Optional<List<EpisodeInfo>> episodes(int showId) 
    {
        return breaker.call(() -> delegate.episodes(showId));
    }
}
