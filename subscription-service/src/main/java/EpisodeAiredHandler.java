import java.time.Clock;

/**
 * Fan-out: one EpisodeAired becomes one NotificationRequested per follower.
 * if that service was down the alerts were lost. Now they wait safely in notification-service's queue.
 */
public class EpisodeAiredHandler extends MessageHandler<EpisodeAired> 
{

    private final SubscriptionRepository subscriptions;
    private final UserRepository users;
    private final MessageBroker broker;
    private final Clock clock;

    public EpisodeAiredHandler(SubscriptionRepository subscriptions, UserRepository users, MessageBroker broker,
                               Clock clock) 
    {
        super(EpisodeAired.class);
        this.subscriptions = subscriptions;
        this.users = users;
        this.broker = broker;
        this.clock = clock;
    }

    @Override
    protected void process(EpisodeAired episode) 
    {
        subscriptions.followersOf(episode.showId()).forEach(s -> users.find(s.userId()).ifPresent(user ->
                broker.publish(Topics.NOTIFICATION_REQUESTED, request(user, episode))));
    }

    private NotificationRequested request(User u, EpisodeAired episode) 
    {
        return new NotificationRequested(Event.newId(), Event.now(clock), u.id(), u.name(), u.channel(), u.email(),
                u.webhookUrl(), u.quietHoursStart(), u.quietHoursEnd(), episode);
    }
}
