/**
 * Drops a request if the user already has a notification for this episode.
 * (MessageHandler already ignores redelivery of the same event id; this catches a different event
 * about the same episode, e.g. if the catalog re-announces it.)
 */
public final class DuplicateFilter extends NotificationFilter 
{

    private final InboxRepository inbox;

    public DuplicateFilter(InboxRepository inbox) 
    {
        this.inbox = inbox;
    }

    @Override
    protected Decision check(NotificationRequested r) 
    {
        return inbox.contains(r.userId(), r.episode().episodeId()) ? Decision.DROP : Decision.CONTINUE;
    }
}
