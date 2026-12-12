import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

/** Users, subscriptions, and the fan-out from one EpisodeAired to many NotificationRequested. */
class SubscriptionTest 
{

    record Published(String routingKey, Event event) { }

    static class RecordingBroker implements MessageBroker 
    {
        final List<Published> published = new ArrayList<>();
        @Override 
        public void publish(String routingKey, Event event) 
        { 
            published.add(new Published(routingKey, event));
        }
        @Override 
        public void subscribe(String queue, String routingKey, MessageHandler<?> handler) { }
        @Override 
        public void close() { }
    }

    /** Knows show 1 ("Severance"); can be switched off. */
    static class FakeCatalog implements CatalogClient 
    {
        boolean down;
        @Override
        public Optional<String> showName(int showId) 
        {
            if (down) throw new CatalogUnavailableException("down");
            return showId == 1 ? Optional.of("Severance") : Optional.empty();
        }
    }

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC);
    private final UserRepository users = new UserRepository();
    private final SubscriptionRepository subscriptions = new SubscriptionRepository();
    private final RecordingBroker broker = new RecordingBroker();
    private final FakeCatalog catalog = new FakeCatalog();
    private final SubscriptionManager manager = new SubscriptionManager(users, subscriptions, catalog, broker, clock);

    private User user(String name, String channel) 
    {
        return manager.createUser(new NewUserRequest(name, name + "@example.com", channel, null, null, null));
    }

    @Test
    void validatesNewUsers() 
    {
        assertEquals("name is required", assertThrows(ApiException.class,
                () -> manager.createUser(new NewUserRequest(" ", null, null, null, null, null))).getMessage());
        assertEquals("channel must be IN_APP, EMAIL or WEBHOOK", assertThrows(ApiException.class,
                () -> manager.createUser(new NewUserRequest("A", null, "sms", null, null, null))).getMessage());
        assertEquals("webhookUrl is required for the WEBHOOK channel", assertThrows(ApiException.class,
                () -> manager.createUser(new NewUserRequest("A", null, "webhook", null, null, null))).getMessage());
        assertEquals("quiet hours must be between 0 and 23", assertThrows(ApiException.class,
                () -> manager.createUser(new NewUserRequest("A", null, null, null, 25, 7))).getMessage());
        User ok = manager.createUser(new NewUserRequest("Ana", null, null, null, null, null));
        assertEquals(1, ok.id(), "failed validations do not use up ids");
        assertEquals(ChannelType.IN_APP, ok.channel());
    }

    @Test
    void subscribingStoresAndPublishesSubscriptionCreated() 
    {
        User ana = user("ana", null);
        assertEquals("Severance", manager.subscribe(ana.id(), 1).showName());
        assertEquals(1, manager.subscriptionsOf(ana.id()).size());
        Published p = broker.published.get(0);
        assertEquals(Topics.SUBSCRIPTION_CREATED, p.routingKey());
        assertEquals(1, ((SubscriptionCreated) p.event()).showId());
    }

    @Test
    void subscribeErrors() 
    {
        User ana = user("ana", null);
        assertEquals(404, assertThrows(ApiException.class, () -> manager.subscribe(99, 1)).status());
        assertEquals("Show 5 not found", assertThrows(ApiException.class, () -> manager.subscribe(ana.id(), 5)).getMessage());
        manager.subscribe(ana.id(), 1);
        assertEquals(409, assertThrows(ApiException.class, () -> manager.subscribe(ana.id(), 1)).status());
        catalog.down = true;
        User ben = user("ben", null);
        assertEquals(503, assertThrows(ApiException.class, () -> manager.subscribe(ben.id(), 1)).status());
        assertTrue(manager.subscriptionsOf(ben.id()).isEmpty(), "nothing stored when the catalog is down");
    }

    @Test
    void episodeAiredFansOutToFollowersOnly() 
    {
        User ana = user("ana", "email");
        User ben = user("ben", null);
        user("cy", null);
        manager.subscribe(ana.id(), 1);
        manager.subscribe(ben.id(), 1);
        broker.published.clear();

        EpisodeAired aired = new EpisodeAired(Event.newId(), "2026-12-20T00:00:00Z", 1, "Severance", 99, 2, 3, "Ep",
                "2026-12-20T00:00:00Z");
        new EpisodeAiredHandler(subscriptions, users, broker, clock).handle(Json.write(aired));

        assertEquals(2, broker.published.size());
        NotificationRequested first = (NotificationRequested) broker.published.get(0).event();
        assertEquals(Topics.NOTIFICATION_REQUESTED, broker.published.get(0).routingKey());
        assertEquals(ChannelType.EMAIL, first.channel());
        assertEquals("ana@example.com", first.email());
        assertEquals(99, first.episode().episodeId());
    }

    @Test
    void unsubscribe() 
    {
        User ana = user("ana", null);
        manager.subscribe(ana.id(), 1);
        manager.unsubscribe(ana.id(), 1);
        assertEquals(404, assertThrows(ApiException.class, () -> manager.unsubscribe(ana.id(), 1)).status());
    }

    @Test
    void listsUsersInIdOrder() 
    {
        user("ana", null);
        user("ben", "email");
        assertEquals(List.of("ana", "ben"), manager.users().stream().map(User::name).toList());
    }
}