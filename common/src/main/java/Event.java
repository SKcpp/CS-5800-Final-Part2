import java.time.Clock;
import java.util.UUID;

/**
 * A message sent between services. Every event has a unique id (used to ignore redeliveries)
 * and the time it happened (ISO-8601 text, so any language can read it).
 */
public interface Event 
{

    String eventId();

    String occurredAt();

    static String newId() 
    {
        return UUID.randomUUID().toString();
    }

    static String now(Clock clock) 
    {
        return clock.instant().toString();
    }
}
