/**
 * subscription-service -> notification-service: "tell this user about this episode".
 * Carries the user's delivery preferences with it (event-carried state transfer), so
 * notification-service never has to call back into subscription-service.
 */
public record NotificationRequested(String eventId, String occurredAt, int userId, String userName,
                                    ChannelType channel, String email, String webhookUrl,
                                    int quietHoursStart, int quietHoursEnd,
                                    EpisodeAired episode) implements Event { }
