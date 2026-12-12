import java.time.Clock;

/** Composition root of subscription-service. */
public final class SubscriptionService implements AutoCloseable 
{

    public record Config(int port, String catalogUrl, String queuePrefix) { }

    private final RestServer http;

    public SubscriptionService(Config config, MessageBroker broker, Clock clock) 
    {
        UserRepository users = new UserRepository();
        SubscriptionRepository subscriptions = new SubscriptionRepository();
        SubscriptionManager manager = new SubscriptionManager(users, subscriptions,
                new HttpCatalogClient(config.catalogUrl()), broker, clock);
        broker.subscribe(config.queuePrefix() + "subscription.episode-aired", Topics.EPISODE_AIRED,
                new EpisodeAiredHandler(subscriptions, users, broker, clock));
        http = new SubscriptionApi(manager).start(config.port());
    }

    public int port() 
    {
        return http.port();
    }

    @Override
    public void close() 
    {
        http.close();
    }
}