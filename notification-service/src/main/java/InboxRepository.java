import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** REPOSITORY: notification-service's own data, the users' inboxes. */
public class InboxRepository 
{

    private final List<Notification> notifications = new CopyOnWriteArrayList<>();
    private final AtomicInteger nextId = new AtomicInteger(1);

    public int nextId() 
    {
        return nextId.getAndIncrement();
    }

    public void save(Notification n) 
    {
        notifications.add(n);
    }

    public boolean contains(int userId, int episodeId) 
    {
        return notifications.stream().anyMatch(n -> n.userId() == userId && n.episodeId() == episodeId);
    }

    /** Newest first. */
    public List<Notification> forUser(int userId) 
    {
        return notifications.stream().filter(n -> n.userId() == userId)
                .sorted(Comparator.comparingInt(Notification::id).reversed()).toList();
    }
}
