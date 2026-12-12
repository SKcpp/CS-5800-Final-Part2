/** RabbitMQ routing keys. One place, so publisher and consumer can never disagree on spelling. */
public final class Topics 
{
    public static final String EXCHANGE = "showpulse.events";
    public static final String SUBSCRIPTION_CREATED = "subscription.created";
    public static final String EPISODE_AIRED = "episode.aired";
    public static final String NOTIFICATION_REQUESTED = "notification.requested";

    private Topics() { }
}
