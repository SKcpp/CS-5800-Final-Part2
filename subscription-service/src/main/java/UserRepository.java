import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;

/** REPOSITORY: subscription-service's own user data. Other services never read it directly. */
public class UserRepository 
{

    private final Map<Integer, User> users = new ConcurrentHashMap<>();
    private final AtomicInteger nextId = new AtomicInteger(1);

    /** Creates the user with the next id. The function may throw (validation) before anything is stored. */
    public User create(IntFunction<User> withId) 
    {
        synchronized (nextId) 
        {
            User user = withId.apply(nextId.get());
            nextId.incrementAndGet();
            users.put(user.id(), user);
            return user;
        }
    }

    public Optional<User> find(int id) 
    {
        return Optional.ofNullable(users.get(id));
    }

    /** All users, ordered by id. */
    public java.util.List<User> findAll() 
    {
        return users.values().stream().sorted(java.util.Comparator.comparingInt(User::id)).toList();
    }
}
