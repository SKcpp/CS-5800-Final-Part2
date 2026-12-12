/**
 * CHAIN OF RESPONSIBILITY pattern.
 * Each filter looks at a request and either decides (DROP, INBOX_ONLY, ...) or passes it on to the
 * next filter. If no filter objects, the answer is DELIVER. New rules (rate limits, muted shows,
 * do not disturb days) are new links in the chain; the handler that uses the chain does not change.
 * In v1 these rules were inline if-statements inside the HTTP handler.
 */
public abstract class NotificationFilter {

    private NotificationFilter next;

    /** Links the filters in the given order and returns the first one. */
    public static NotificationFilter chain(NotificationFilter first, NotificationFilter... rest) 
    {
        NotificationFilter current = first;
        for (NotificationFilter f : rest) 
        {
            current.next = f;
            current = f;
        }
        return first;
    }

    public final Decision apply(NotificationRequested request) 
    {
        Decision decision = check(request);
        if (decision != Decision.CONTINUE)
        {
            return decision;
        }
        return next == null ? Decision.DELIVER : next.apply(request);
    }

    protected abstract Decision check(NotificationRequested request);
}
