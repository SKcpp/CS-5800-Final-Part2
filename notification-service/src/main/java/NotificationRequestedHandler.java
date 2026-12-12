import java.time.Clock;

/** filter chain -> (maybe) delivery strategy -> inbox. */
public class NotificationRequestedHandler extends MessageHandler<NotificationRequested> 
{

    private final NotificationFilter filters;
    private final DeliveryChannelFactory channels;
    private final InboxRepository inbox;
    private final Clock clock;

    public NotificationRequestedHandler(NotificationFilter filters, DeliveryChannelFactory channels,
                                        InboxRepository inbox, Clock clock) 
    {
        super(NotificationRequested.class);
        this.filters = filters;
        this.channels = channels;
        this.inbox = inbox;
        this.clock = clock;
    }

    @Override
    protected void validate(NotificationRequested r) 
    {
        super.validate(r);
        if (r.episode() == null || r.channel() == null) 
        {
            throw new IllegalArgumentException("NotificationRequested needs an episode and a channel");
        }
    }

    @Override
    protected void process(NotificationRequested r) 
    {
        Decision decision = filters.apply(r);
        if (decision == Decision.DROP)
        {
            return;
        }

        String message = Notification.messageFor(r);
        NotificationStatus status = NotificationStatus.SILENT;
        if (decision == Decision.DELIVER) 
        {
            status = channels.forType(r.channel()).deliver(r, message)
                    ? NotificationStatus.DELIVERED : NotificationStatus.FAILED;
        }
        inbox.save(new Notification(inbox.nextId(), r.userId(), r.episode().episodeId(), r.episode().showName(),
                r.episode().label(), message, r.channel(), status, clock.instant().toString()));
    }
}
