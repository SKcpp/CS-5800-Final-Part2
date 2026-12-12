import java.time.Clock;

/** Composition root of notification-service. */
public final class NotificationService implements AutoCloseable 
{

    public record Config(int port, String queuePrefix) { }

    private final RestServer http;

    public NotificationService(Config config, MessageBroker broker, Clock clock) 
    {
        InboxRepository inbox = new InboxRepository();
        EmailGateway email = new SimulatedEmailGateway();
        NotificationFilter filters = NotificationFilter.chain(new DuplicateFilter(inbox), new QuietHoursFilter(clock));
        broker.subscribe(config.queuePrefix() + "notification.notification-requested", Topics.NOTIFICATION_REQUESTED,
                new NotificationRequestedHandler(filters, DeliveryChannelFactory.standard(email), inbox, clock));
        http = new NotificationApi(inbox, email).start(config.port());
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
