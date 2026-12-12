import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.logging.Logger;

/**
 * Watches tracked shows for newly aired episodes and publishes an {@link EpisodeAired} event for each.
 * When a show is first tracked, every episode that has already aired is marked as announced, so
 * followers are told only about episodes that air after they subscribe.
 */
public class EpisodeTracker 
{

    private static final Logger LOG = Logger.getLogger(EpisodeTracker.class.getName());

    private final ShowProvider provider;
    private final TrackedShowRepository repository;
    private final MessageBroker broker;
    private final Clock clock;

    public EpisodeTracker(ShowProvider provider, TrackedShowRepository repository, MessageBroker broker, Clock clock) 
    {
        this.provider = provider;
        this.repository = repository;
        this.broker = broker;
        this.clock = clock;
    }

    public void track(int showId, String name) 
    {
        if (repository.find(showId).isPresent())
        {
            return;
        }
        TrackedShow show = new TrackedShow(showId, name);
        Instant now = clock.instant();
        episodesOf(showId).stream().filter(e -> e.hasAiredBy(now)).forEach(e -> show.markAnnounced(e.id()));
        repository.addIfAbsent(show);
        LOG.info(() -> "Tracking " + name + " (" + show.announcedCount() + " episodes already aired)");
    }

    /** Checks every tracked show once. Returns how many EpisodeAired events were published. */
    public int scanAll() 
    {
        int published = 0;
        for (TrackedShow show : repository.findAll()) 
        {
            try 
            {
                published += scan(show);
            } 
            catch (ProviderUnavailableException e) 
            {
                LOG.warning("Skipping " + show.name() + ": " + e.getMessage());
            }
        }
        return published;
    }

    /**
     * Demo/admin helper: publishes the most recently aired episode of a tracked show again, so the whole
     * message flow can be shown live without waiting for a real episode to air. Returns 0 or 1.
     */
    public int replayLatest(int showId) 
    {
        TrackedShow show = repository.find(showId)
                .orElseThrow(() -> new IllegalArgumentException("Show " + showId + " is not tracked"));
        Instant now = clock.instant();
        return episodesOf(showId).stream()
                .filter(e -> e.hasAiredBy(now))
                .max(java.util.Comparator.comparing(EpisodeInfo::airstamp))
                .map(e -> {
                    show.markAnnounced(e.id());
                    broker.publish(Topics.EPISODE_AIRED, new EpisodeAired(Event.newId(), Event.now(clock),
                            show.showId(), show.name(), e.id(), e.season(), e.number(), e.name(), e.airstamp()));
                    return 1;
                })
                .orElse(0);
    }

    private int scan(TrackedShow show) 
    {
        Instant now = clock.instant();
        int published = 0;
        for (EpisodeInfo e : episodesOf(show.showId())) 
        {
            if (e.hasAiredBy(now) && show.markAnnounced(e.id())){
                broker.publish(Topics.EPISODE_AIRED, new EpisodeAired(Event.newId(), Event.now(clock),
                        show.showId(), show.name(), e.id(), e.season(), e.number(), e.name(), e.airstamp()));
                published++;
            }
        }
        return published;
    }

    private List<EpisodeInfo> episodesOf(int showId) 
    {
        return provider.episodes(showId).orElse(List.of());
    }
}
