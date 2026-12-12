import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** REPOSITORY: who follows what. */
public class SubscriptionRepository 
{

    private final List<Subscription> subscriptions = new CopyOnWriteArrayList<>();

    public boolean exists(int userId, int showId) 
    {
        return subscriptions.stream().anyMatch(s -> s.userId() == userId && s.showId() == showId);
    }

    public void add(Subscription subscription) 
    {
        subscriptions.add(subscription);
    }

    public boolean remove(int userId, int showId) 
    {
        return subscriptions.removeIf(s -> s.userId() == userId && s.showId() == showId);
    }

    public List<Subscription> forUser(int userId) 
    {
        return subscriptions.stream().filter(s -> s.userId() == userId).toList();
    }

    public List<Subscription> followersOf(int showId) 
    {
        return subscriptions.stream().filter(s -> s.showId() == showId).toList();
    }
}