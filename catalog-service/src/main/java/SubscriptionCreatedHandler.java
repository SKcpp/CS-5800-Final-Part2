/** When anyone follows a show, start tracking it. (v1 did this with a synchronous REST call.) */
public class SubscriptionCreatedHandler extends MessageHandler<SubscriptionCreated> 
{

    private final EpisodeTracker tracker;

    public SubscriptionCreatedHandler(EpisodeTracker tracker) 
    {
        super(SubscriptionCreated.class);
        this.tracker = tracker;
    }

    @Override
    protected void process(SubscriptionCreated event) 
    {
        tracker.track(event.showId(), event.showName());
    }
}
