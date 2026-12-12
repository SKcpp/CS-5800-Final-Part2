import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Composition root of catalog-service: builds the object graph, subscribes, starts HTTP and the scanner. */
public final class CatalogService implements AutoCloseable 
{

    public record Config(int port, String tvmazeUrl, Duration cacheTtl, int breakerFailures, Duration breakerOpenFor,
                         long scanIntervalSeconds, String queuePrefix) 
    {
        public static Config defaults(int port, String tvmazeUrl) 
        {
            return new Config(port, tvmazeUrl, Duration.ofMinutes(10), 3, Duration.ofSeconds(30), 900, "");
        }
    }

    private final RestServer http;
    private final ScheduledExecutorService scheduler;

    public CatalogService(Config config, MessageBroker broker, Clock clock) 
    {
        ShowProvider provider = new CachingShowProvider(
                new ResilientShowProvider(
                        new TvMazeShowProvider(config.tvmazeUrl()),
                        new CircuitBreaker(config.breakerFailures(), config.breakerOpenFor(), clock)),
                config.cacheTtl(), clock);
        TrackedShowRepository tracked = new TrackedShowRepository();
        EpisodeTracker tracker = new EpisodeTracker(provider, tracked, broker, clock);

        broker.subscribe(config.queuePrefix() + "catalog.subscription-created", Topics.SUBSCRIPTION_CREATED,
                new SubscriptionCreatedHandler(tracker));
        http = new CatalogApi(provider, tracker, tracked).start(config.port());

        if (config.scanIntervalSeconds() > 0) 
        {
            scheduler = Executors.newSingleThreadScheduledExecutor();
            scheduler.scheduleAtFixedRate(tracker::scanAll, config.scanIntervalSeconds(),
                    config.scanIntervalSeconds(), TimeUnit.SECONDS);
        } 
        else 
        {
            scheduler = null;
        }
    }

    public int port() 
    {
        return http.port();
    }

    @Override
    public void close() 
    {
        if (scheduler != null)
        {
            scheduler.shutdownNow();
        }
        http.close();
    }
}
