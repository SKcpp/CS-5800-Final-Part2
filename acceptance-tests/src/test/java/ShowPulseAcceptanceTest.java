import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Acceptance tests: each scenario uses only the public REST APIs of the running services, the
 * way a client app would. The fake TVmaze has Severance (id 44933) with four episodes that aired
 * before "now" and S2E3 airing on 2026-12-20.
 *
 * This class runs every scenario with the in-memory broker; {@link ShowPulseRabbitMqAcceptanceTest}
 * runs the same scenarios through a real RabbitMQ.
 */
class ShowPulseAcceptanceTest 
{

    private static final int SEVERANCE = 44933;
    private ShowPulseSystem sys;

    @BeforeEach
    void start() throws Exception 
    {
        sys = createSystem();
    }

    protected ShowPulseSystem createSystem() throws Exception 
    {
        return new ShowPulseSystem(false);
    }

    @AfterEach
    void stop() throws Exception 
    {
        if (sys != null) sys.close();
    }

    // ---------------------------------------------------------------- helpers

    private int createUser(String json) 
    {
        Http.Response r = Http.post(sys.subscriptionUrl() + "/users", json);
        assertEquals(201, r.status(), String.valueOf(r.body()));
        return r.body().get("id").asInt();
    }

    private void follow(int userId, int showId) 
    {
        Http.Response r = Http.post(sys.subscriptionUrl() + "/users/" + userId + "/subscriptions", "{\"showId\":" + showId + "}");
        assertEquals(201, r.status(), String.valueOf(r.body()));
        Http.await(sys.catalogUrl() + "/tracked", body -> body.toString().contains("\"showId\":" + showId));
    }

    /** Moves time past the next episode's air date and asks the catalog to check for new episodes. */
    private int nextEpisodeAirs() 
    {
        sys.clock.advance(Duration.ofDays(19));     // 2026-12-01 -> 2026-12-20 23:30
        return Http.post(sys.catalogUrl() + "/admin/scan", "").body().get("published").asInt();
    }

    private String inbox(int userId) 
    {
        return sys.notificationUrl() + "/users/" + userId + "/notifications";
    }

    // ---------------------------------------------------------------- scenarios

    @Test
    @DisplayName("AT1 Search: shows come from the public TVmaze API, cleaned up")
    void searchShows() 
    {
        Http.Response r = Http.get(sys.catalogUrl() + "/shows/search?q=severance");
        assertEquals(200, r.status());
        JsonNode first = r.body().get(0);
        assertEquals(SEVERANCE, first.get("id").asInt());
        assertEquals("Severance", first.get("name").asText());
        assertEquals("Apple TV", first.get("network").asText());
        assertTrue(first.get("genres").toString().contains("Drama"));
        assertFalse(first.get("summary").asText().contains("<"), "HTML is stripped from summaries");
        assertEquals("Test Network", r.body().get(1).get("network").asText());
        assertEquals(400, Http.get(sys.catalogUrl() + "/shows/search?q=").status());
    }

    @Test
    @DisplayName("AT2 Subscribe: a user follows a show through the REST API")
    void subscribe() 
    {
        int ana = createUser("{\"name\":\"Ana\"}");
        follow(ana, SEVERANCE);
        JsonNode subs = Http.get(sys.subscriptionUrl() + "/users/" + ana + "/subscriptions").body();
        assertEquals(1, subs.size());
        assertEquals("Severance", subs.get(0).get("showName").asText());
        JsonNode tracked = Http.get(sys.catalogUrl() + "/tracked").body().get(0);
        assertEquals(4, tracked.get("announced").asInt(), "episodes that already aired are not announced");

        assertEquals(409, Http.post(sys.subscriptionUrl() + "/users/" + ana + "/subscriptions", "{\"showId\":44933}").status());
        Http.Response unknownShow = Http.post(sys.subscriptionUrl() + "/users/" + ana + "/subscriptions", "{\"showId\":999}");
        assertEquals(404, unknownShow.status());
        assertEquals("Show 999 not found", unknownShow.body().get("error").asText());
        assertEquals(404, Http.post(sys.subscriptionUrl() + "/users/77/subscriptions", "{\"showId\":44933}").status());
    }

    @Test
    @DisplayName("AT3 Validation: invalid users are rejected with 400 and a reason")
    void invalidUsers() 
    {
        Http.Response noName = Http.post(sys.subscriptionUrl() + "/users", "{\"channel\":\"IN_APP\"}");
        assertEquals(400, noName.status());
        assertEquals("name is required", noName.body().get("error").asText());
        assertEquals("email is required for the EMAIL channel",
                Http.post(sys.subscriptionUrl() + "/users", "{\"name\":\"B\",\"channel\":\"EMAIL\"}").body().get("error").asText());
        assertEquals(400, Http.post(sys.subscriptionUrl() + "/users", "{\"name\":\"B\",\"channel\":\"SMS\"}").status());
    }

    @Test
    @DisplayName("AT4 New episode: followers get an in-app notification after it airs")
    void newEpisodeReachesInbox() 
    {
        int ana = createUser("{\"name\":\"Ana\"}");
        follow(ana, SEVERANCE);
        assertEquals(0, Http.post(sys.catalogUrl() + "/admin/scan", "").body().get("published").asInt(),
                "nothing new before the air date");
        assertEquals(1, nextEpisodeAirs());

        JsonNode inbox = Http.await(inbox(ana), body -> body.size() == 1);
        JsonNode n = inbox.get(0);
        assertEquals("S2E3", n.get("episode").asText());
        assertEquals("DELIVERED", n.get("status").asText());
        assertEquals("New episode of Severance: S2E3 \"Fixture Episode Six\"", n.get("message").asText());
    }

    @Test
    @DisplayName("AT5 Email channel: an email is sent to users who chose email")
    void emailChannel() 
    {
        int ben = createUser("{\"name\":\"Ben\",\"channel\":\"EMAIL\",\"email\":\"ben@example.com\"}");
        follow(ben, SEVERANCE);
        nextEpisodeAirs();
        JsonNode emails = Http.await(sys.notificationUrl() + "/emails", body -> body.size() == 1);
        assertEquals("ben@example.com", emails.get(0).get("to").asText());
        assertEquals("New episode: Severance S2E3", emails.get(0).get("subject").asText());
    }

    @Test
    @DisplayName("AT6 Quiet hours: during quiet hours the alert goes to the inbox only")
    void quietHours() 
    {
        int cy = createUser("{\"name\":\"Cy\",\"channel\":\"EMAIL\",\"email\":\"cy@example.com\","
                + "\"quietHoursStart\":22,\"quietHoursEnd\":7}");
        follow(cy, SEVERANCE);
        nextEpisodeAirs();                                   // it is 23:30 UTC
        JsonNode inbox = Http.await(inbox(cy), body -> body.size() == 1);
        assertEquals("SILENT", inbox.get(0).get("status").asText());
        assertEquals(0, Http.get(sys.notificationUrl() + "/emails").body().size());
    }

    @Test
    @DisplayName("AT7 Webhook channel: the alert is POSTed to the user's webhook")
    void webhookChannel() 
    {
        int dee = createUser("{\"name\":\"Dee\",\"channel\":\"WEBHOOK\",\"webhookUrl\":\"" + sys.webhook.url() + "\"}");
        follow(dee, SEVERANCE);
        nextEpisodeAirs();
        Http.await(inbox(dee), body -> body.size() == 1);
        assertEquals(1, sys.webhook.received().size());
        assertTrue(sys.webhook.received().get(0).contains("Severance"));
    }

    @Test
    @DisplayName("AT8 Only followers are notified, and only once per episode")
    void onlyFollowersOnce() 
    {
        int ana = createUser("{\"name\":\"Ana\"}");
        int eve = createUser("{\"name\":\"Eve\"}");
        follow(ana, SEVERANCE);
        nextEpisodeAirs();
        Http.await(inbox(ana), body -> body.size() == 1);
        assertEquals(0, Http.post(sys.catalogUrl() + "/admin/scan", "").body().get("published").asInt(),
                "an episode is announced once");
        assertEquals(1, Http.settle(inbox(ana)).size());
        assertEquals(0, Http.get(inbox(eve)).body().size());
    }

    @Test
    @DisplayName("AT9 Unsubscribe: no alerts after unfollowing")
    void unsubscribe() 
    {
        int ana = createUser("{\"name\":\"Ana\"}");
        follow(ana, SEVERANCE);
        assertEquals(204, Http.delete(sys.subscriptionUrl() + "/users/" + ana + "/subscriptions/" + SEVERANCE).status());
        assertEquals(404, Http.delete(sys.subscriptionUrl() + "/users/" + ana + "/subscriptions/" + SEVERANCE).status());
        nextEpisodeAirs();
        assertEquals(0, Http.settle(inbox(ana)).size());
    }

    @Test
    @DisplayName("AT10 TVmaze outage: shows seen before are still served; new lookups fail with 503")
    void tvmazeOutage() 
    {
        assertEquals(200, Http.get(sys.catalogUrl() + "/shows/search?q=severance").status());
        sys.tvmaze.setDown(true);
        Http.Response cached = Http.get(sys.catalogUrl() + "/shows/" + SEVERANCE);
        assertEquals(200, cached.status());
        assertEquals("Severance", cached.body().get("name").asText());
        Http.Response search = Http.get(sys.catalogUrl() + "/shows/search?q=lost");
        assertEquals(503, search.status());
        assertEquals("TV data provider unavailable", search.body().get("error").asText());
    }

    @Test
    @DisplayName("AT11 Circuit breaker: after repeated TVmaze failures, calls fail fast without contacting TVmaze")
    void circuitBreaker() 
    {
        sys.tvmaze.setDown(true);
        for (int i = 0; i < 3; i++) 
            {
            assertEquals(503, Http.get(sys.catalogUrl() + "/shows/search?q=lost").status());
        }
        int callsSoFar = sys.tvmaze.requestCount();
        assertEquals(503, Http.get(sys.catalogUrl() + "/shows/search?q=lost").status());
        assertEquals(callsSoFar, sys.tvmaze.requestCount(), "circuit is open: TVmaze was not called");

        sys.tvmaze.setDown(false);
        sys.clock.advance(Duration.ofSeconds(31));          // open period over: one trial call is allowed
        assertEquals(200, Http.get(sys.catalogUrl() + "/shows/search?q=severance").status());
    }
}
