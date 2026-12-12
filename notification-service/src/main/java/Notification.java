/** One alert in a user's inbox. This is also the JSON returned by GET /users/{id}/notifications. */
public record Notification(int id, int userId, int episodeId, String showName, String episode, String message,
                           ChannelType channel, NotificationStatus status, String createdAt) 
{

    public static String messageFor(NotificationRequested r) 
    {
        return "New episode of " + r.episode().showName() + ": " + r.episode().label()
                + " \"" + r.episode().episodeName() + "\"";
    }
}
