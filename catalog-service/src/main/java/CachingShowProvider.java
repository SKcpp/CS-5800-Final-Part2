import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * PROXY pattern (caching proxy).
 * Has the same interface as the real provider and stands in front of it. Show details and
 * episode lists are kept for {@code ttl}. A fresh entry is answered without any network call.
 * If the real provider fails and an older (stale) copy exists, the stale copy is returned
 * instead of an error: users can still see and follow shows while TVmaze is down.
 * Search results are not cached (queries vary), but they warm the show cache.
 */
public final class CachingShowProvider implements ShowProvider 
{

    private record Entry<T>(T value, Instant storedAt) { }

    private final ShowProvider delegate;
    private final Duration ttl;
    private final Clock clock;
    private final Map<Integer, Entry<ShowInfo>> shows = new ConcurrentHashMap<>();
    private final Map<Integer, Entry<List<EpisodeInfo>>> episodes = new ConcurrentHashMap<>();

    public CachingShowProvider(ShowProvider delegate, Duration ttl, Clock clock) 
    {
        this.delegate = delegate;
        this.ttl = ttl;
        this.clock = clock;
    }

    @Override
    public List<ShowInfo> search(String query) 
    {
        List<ShowInfo> results = delegate.search(query);
        results.forEach(s -> shows.put(s.id(), new Entry<>(s, clock.instant())));
        return results;
    }

    @Override
    public Optional<ShowInfo> show(int id) 
    {
        return cached(shows, id, () -> delegate.show(id));
    }

    @Override
    public Optional<List<EpisodeInfo>> episodes(int showId) 
    {
        return cached(episodes, showId, () -> delegate.episodes(showId));
    }

    private <T> Optional<T> cached(Map<Integer, Entry<T>> cache, int key, Supplier<Optional<T>> load) 
    {
        Entry<T> entry = cache.get(key);
        if (entry != null && clock.instant().isBefore(entry.storedAt().plus(ttl))) 
        {
            return Optional.of(entry.value());
        }
        try 
        {
            Optional<T> loaded = load.get();
            loaded.ifPresent(v -> cache.put(key, new Entry<>(v, clock.instant())));
            return loaded;
        } 
        catch (ProviderUnavailableException e) 
        {
            if (entry != null)
            {
                return Optional.of(entry.value());
            }
            throw e;
        }
    }
}
