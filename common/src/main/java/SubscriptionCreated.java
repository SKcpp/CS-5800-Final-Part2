/** subscription-service -> catalog-service: "someone follows this show, start watching it for new episodes". */
public record SubscriptionCreated(String eventId, String occurredAt, int userId, int showId, String showName)
        implements Event { }
