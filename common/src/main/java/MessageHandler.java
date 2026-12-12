import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * TEMPLATE METHOD pattern.
 * Every consumer in every service handles a message the same way:
 * <ol>
 *   <li>parse the JSON into the event type,</li>
 *   <li>validate it,</li>
 *   <li>skip it if this event id was already processed (RabbitMQ delivers "at least once"),</li>
 *   <li>process it (the only step each handler writes),</li>
 *   <li>on failure, forget the id so a redelivery can retry, and rethrow so the broker rejects it.</li>
 * </ol>
 */
public abstract class MessageHandler<T extends Event> 
{

    private static final Logger LOG = Logger.getLogger(MessageHandler.class.getName());
    private final Class<T> type;
    private final Set<String> processed = ConcurrentHashMap.newKeySet();

    protected MessageHandler(Class<T> type) 
    {
        this.type = type;
    }

    /** The template method. Final: subclasses cannot skip the steps. */
    public final void handle(byte[] body) 
    {
        T event = Json.read(body, type);
        validate(event);
        if (!processed.add(event.eventId())) 
        {
            LOG.info(() -> "Ignoring duplicate " + type.getSimpleName() + " " + event.eventId());
            return;
        }
        try 
        {
            process(event);
        } 
        catch (RuntimeException e) 
        {
            processed.remove(event.eventId());
            throw e;
        }
    }

    /** Hook: reject malformed events. Default checks that there is an id. */
    protected void validate(T event) 
    {
        if (event.eventId() == null || event.eventId().isBlank()) 
        {
            throw new IllegalArgumentException(type.getSimpleName() + " without eventId");
        }
    }

    /** The one step each concrete handler implements. */
    protected abstract void process(T event);
}
