import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

/** Chain of Responsibility filters, Strategy/Factory channels, and the handler that combines them. */
class NotificationTest 
{

    private final Clock elevenPm = Clock.fixed(Instant.parse("2026-12-20T23:30:00Z"), ZoneOffset.UTC);
    private final InboxRepository inbox = new InboxRepository();
    private final SimulatedEmailGateway email = new SimulatedEmailGateway();

    private static NotificationRequested request(int userId, ChannelType channel, int quietStart, int quietEnd,
                                                 String webhookUrl) 
    {
        EpisodeAired ep = new EpisodeAired("ep-ev", "2026-12-20T00:00:00Z", 1, "Severance", 99, 2, 3, "Ep Three",
                "2026-12-20T02:00:00Z");
        return new NotificationRequested(Event.newId(), "2026-12-20T00:00:00Z", userId, "U" + userId, channel,
                "u" + userId + "@example.com", webhookUrl, quietStart, quietEnd, ep);
    }

    private NotificationRequestedHandler handler() 
    {
        return new NotificationRequestedHandler(
                NotificationFilter.chain(new DuplicateFilter(inbox), new QuietHoursFilter(elevenPm)),
                DeliveryChannelFactory.standard(email), inbox, elevenPm);
    }

    @Test
    void quietHoursIncludingMidnightWrap() 
    {
        QuietHoursFilter f = new QuietHoursFilter(elevenPm);
        assertEquals(Decision.INBOX_ONLY, f.apply(request(1, ChannelType.EMAIL, 22, 7, null)));
        assertEquals(Decision.DELIVER, f.apply(request(1, ChannelType.EMAIL, 8, 22, null)));
        assertEquals(Decision.DELIVER, f.apply(request(1, ChannelType.EMAIL, 0, 0, null)), "start == end: none");
    }

    @Test
    void chainStopsAtTheFirstDecision() 
    {
        List<String> visited = new ArrayList<>();
        NotificationFilter a = new NotificationFilter() 
        {
            @Override protected Decision check(NotificationRequested r) { visited.add("a"); return Decision.CONTINUE; }
        };
        NotificationFilter b = new NotificationFilter() 
        {
            @Override protected Decision check(NotificationRequested r) { visited.add("b"); return Decision.DROP; }
        };
        NotificationFilter c = new NotificationFilter() 
        {
            @Override protected Decision check(NotificationRequested r) { visited.add("c"); return Decision.CONTINUE; }
        };
        assertEquals(Decision.DROP, NotificationFilter.chain(a, b, c).apply(request(1, ChannelType.IN_APP, 0, 0, null)));
        assertEquals(List.of("a", "b"), visited);
    }

    @Test
    void factoryReturnsTheStrategyForEachChannel() 
    {
        DeliveryChannelFactory f = DeliveryChannelFactory.standard(email);
        assertInstanceOf(EmailChannel.class, f.forType(ChannelType.EMAIL));
        assertInstanceOf(WebhookChannel.class, f.forType(ChannelType.WEBHOOK));
        assertThrows(IllegalArgumentException.class,
                () -> new DeliveryChannelFactory(List.of()).forType(ChannelType.IN_APP));
    }

    @Test
    void emailUserGetsEmailAndInboxEntry() 
    {
        handler().handle(Json.write(request(1, ChannelType.EMAIL, 0, 0, null)));
        Notification n = inbox.forUser(1).get(0);
        assertEquals(NotificationStatus.DELIVERED, n.status());
        assertEquals("New episode of Severance: S2E3 \"Ep Three\"", n.message());
        assertEquals("New episode: Severance S2E3", email.sent().get(0).subject());
    }

    @Test
    void quietHoursKeepInboxEntryButSendNothing() 
    {
        handler().handle(Json.write(request(1, ChannelType.EMAIL, 22, 7, null)));
        assertEquals(NotificationStatus.SILENT, inbox.forUser(1).get(0).status());
        assertTrue(email.sent().isEmpty());
    }

    @Test
    void secondRequestForSameEpisodeIsDropped() 
    {
        NotificationRequestedHandler h = handler();
        h.handle(Json.write(request(1, ChannelType.IN_APP, 0, 0, null)));
        h.handle(Json.write(request(1, ChannelType.IN_APP, 0, 0, null)));   // new event id, same episode
        assertEquals(1, inbox.forUser(1).size());
    }

    @Test
    void webhookSuccessAndFailure() throws Exception 
    {
        HttpServer hook = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        List<String> bodies = new ArrayList<>();
        hook.createContext("/ok", ex -> {
            bodies.add(new String(ex.getRequestBody().readAllBytes()));
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        hook.start();
        try 
        {
            String base = "http://localhost:" + hook.getAddress().getPort();
            NotificationRequestedHandler h = handler();
            h.handle(Json.write(request(1, ChannelType.WEBHOOK, 0, 0, base + "/ok")));
            h.handle(Json.write(request(2, ChannelType.WEBHOOK, 0, 0, base + "/missing")));
            assertEquals(NotificationStatus.DELIVERED, inbox.forUser(1).get(0).status());
            assertEquals(NotificationStatus.FAILED, inbox.forUser(2).get(0).status());
            assertTrue(bodies.get(0).contains("\"text\":\"New episode of Severance"));
        } 
        finally 
        {
            hook.stop(0);
        }
    }

    @Test
    void requestsWithoutEpisodeAreRejected() 
    {
        NotificationRequested bad = new NotificationRequested("id", "t", 1, "U", ChannelType.IN_APP, null, null, 0, 0, null);
        assertThrows(IllegalArgumentException.class, () -> handler().handle(Json.write(bad)));
    }
}
