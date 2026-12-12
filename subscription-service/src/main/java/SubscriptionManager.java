import java.time.Clock;
import java.util.List;

/** The use cases of subscription-service. The REST layer and the message handler both call these. */
public class SubscriptionManager 
{

    private final UserRepository users;
    private final SubscriptionRepository subscriptions;
    private final CatalogClient catalog;
    private final MessageBroker broker;
    private final Clock clock;

    public SubscriptionManager(UserRepository users, SubscriptionRepository subscriptions, CatalogClient catalog,
                               MessageBroker broker, Clock clock) 
    {
        this.users = users;
        this.subscriptions = subscriptions;
        this.catalog = catalog;
        this.broker = broker;
        this.clock = clock;
    }

    public User createUser(NewUserRequest request) 
    {
        try 
        {
            return users.create(request::toUser);
        } 
        catch (IllegalArgumentException e) 
        {
            throw ApiException.badRequest(e.getMessage());
        }
    }

    public List<User> users() 
    {
        return users.findAll();
    }

    public User user(int id) 
    {
        return users.find(id).orElseThrow(() -> ApiException.notFound("User " + id + " not found"));
    }

    /** Validates with the catalog (sync REST), stores, then tells the catalog to track the show (async event). */
    public Subscription subscribe(int userId, int showId) 
    {
        user(userId);
        if (subscriptions.exists(userId, showId)) 
        {
            throw new ApiException(409, "Already subscribed to show " + showId);
        }
        String showName;
        try 
        {
            showName = catalog.showName(showId)
                    .orElseThrow(() -> ApiException.notFound("Show " + showId + " not found"));
        } 
        catch (CatalogClient.CatalogUnavailableException e) 
        {
            throw ApiException.unavailable("Catalog unavailable");
        }
        Subscription subscription = new Subscription(userId, showId, showName);
        subscriptions.add(subscription);
        broker.publish(Topics.SUBSCRIPTION_CREATED,
                new SubscriptionCreated(Event.newId(), Event.now(clock), userId, showId, showName));
        return subscription;
    }

    public List<Subscription> subscriptionsOf(int userId) 
    {
        user(userId);
        return subscriptions.forUser(userId);
    }

    public void unsubscribe(int userId, int showId) 
    {
        if (!subscriptions.remove(userId, showId)) throw ApiException.notFound("Subscription not found");
    }
}
