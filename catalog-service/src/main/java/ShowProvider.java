import java.util.List;
import java.util.Optional;

/**
 * Where show data comes from (a "port"). The rest of the catalog depends only on this interface.
 * The real data source is wrapped in layers that all implement it:
 * <pre>
 *   CachingShowProvider (Proxy)  ->  ResilientShowProvider (Circuit Breaker)  ->  TvMazeShowProvider (Adapter)
 * </pre>
 * Every method may throw {@link ProviderUnavailableException}.
 */
public interface ShowProvider 
{

    List<ShowInfo> search(String query);

    /** Empty if the show does not exist. */
    Optional<ShowInfo> show(int id);

    /** Empty if the show does not exist. */
    Optional<List<EpisodeInfo>> episodes(int showId);
}
