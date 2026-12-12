import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** catalog-service's own data: which shows it is watching. No other service reads or writes it. */
public class TrackedShowRepository 
{

    private final Map<Integer, TrackedShow> shows = new ConcurrentHashMap<>();

    public Optional<TrackedShow> find(int showId) 
    {
        return Optional.ofNullable(shows.get(showId));
    }

    /** Stores the show unless it is already tracked; returns true if it was added. */
    public boolean addIfAbsent(TrackedShow show) 
    {
        return shows.putIfAbsent(show.showId(), show) == null;
    }

    public Collection<TrackedShow> findAll() 
    {
        return shows.values();
    }
}
