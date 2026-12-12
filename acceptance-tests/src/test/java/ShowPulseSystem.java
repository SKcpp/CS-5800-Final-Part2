import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

/**
 * Test harness: starts the whole system in one JVM (fake TVmaze, webhook receiver and the three
 * services on random ports). Messages go either through a real RabbitMQ broker (each service has
 * its own connection, like separate processes) or through the in-memory broker.
 * Each run uses its own exchange and queue names so runs cannot see each other's messages.
 */
public final class ShowPulseSystem implements AutoCloseable 
{

    public final MutableClock clock = new MutableClock(Instant.parse("2026-12-01T23:30:00Z"));
    public final FakeTvMaze tvmaze;
    public final WebhookReceiver webhook;
    private final List<MessageBroker> brokers = new ArrayList<>();
    private final NotificationService notifications;
    private final CatalogService catalog;
    private final SubscriptionService subscriptions;
    private final String runId = "test-" + UUID.randomUUID() + ".";
    private final boolean rabbit;

    public ShowPulseSystem(boolean useRabbitMq) throws Exception 
    {
        this.rabbit = useRabbitMq;
        tvmaze = new FakeTvMaze();
        webhook = new WebhookReceiver();
        InMemoryBroker shared = new InMemoryBroker();
        notifications = new NotificationService(new NotificationService.Config(0, runId),
                broker("notification-service", shared), clock);
        catalog = new CatalogService(new CatalogService.Config(0, tvmaze.url(), Duration.ofMinutes(10), 3,
                Duration.ofSeconds(30), 0, runId), broker("catalog-service", shared), clock);
        subscriptions = new SubscriptionService(new SubscriptionService.Config(0, catalogUrl(), runId),
                broker("subscription-service", shared), clock);
    }

    private MessageBroker broker(String serviceName, InMemoryBroker shared) 
    {
        MessageBroker b = rabbit
                ? new RabbitMqBroker(new RabbitMqBroker.Settings(rabbitHost(), rabbitPort(), exchange(), serviceName, true))
                : shared;
        if (!brokers.contains(b))
        {
            brokers.add(b);
        }
        return b;
    }

    public String catalogUrl() 
    {
        return "http://localhost:" + catalog.port();
    }

    public String subscriptionUrl() 
    {
        return "http://localhost:" + subscriptions.port();
    }

    public String notificationUrl() 
    {
        return "http://localhost:" + notifications.port();
    }

    private String exchange() 
    {
        return runId + "events";
    }

    static String rabbitHost() 
    {
        String v = System.getenv("RABBITMQ_HOST");
        return v == null || v.isBlank() ? "localhost" : v;
    }

    static int rabbitPort() 
    {
        String v = System.getenv("RABBITMQ_PORT");
        return v == null || v.isBlank() ? 5672 : Integer.parseInt(v);
    }

    static boolean rabbitAvailable() 
    {
        ConnectionFactory f = new ConnectionFactory();
        f.setHost(rabbitHost());
        f.setPort(rabbitPort());
        f.setConnectionTimeout(2000);
        try (Connection c = f.newConnection()) 
        {
            return c.isOpen();
        } 
        catch (Exception e) 
        {
            return false;
        }
    }

    @Override
    public void close() throws Exception 
    {
        subscriptions.close();
        catalog.close();
        notifications.close();
        brokers.forEach(MessageBroker::close);
        webhook.close();
        tvmaze.close();
        if (rabbit) 
        {
            ConnectionFactory f = new ConnectionFactory();
            f.setHost(rabbitHost());
            f.setPort(rabbitPort());
            try (Connection c = f.newConnection(); Channel ch = c.createChannel()) 
            {
                ch.exchangeDelete(exchange());
            }
        }
    }
}
