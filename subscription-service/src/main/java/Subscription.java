/** A user follows a show. The show name is copied here so lists need no call to the catalog. */
public record Subscription(int userId, int showId, String showName) { }
