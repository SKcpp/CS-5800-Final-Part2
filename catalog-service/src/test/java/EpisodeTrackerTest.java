import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Detecting newly aired episodes and publishing them. */
class EpisodeTrackerTest 
{

    /** Captures published events instead of sending them. */
    static class RecordingBroker implements MessageBroker 
    {
        final List<Event> published = new ArrayList<>();
        @Override 
        public void publish(String routingKey, Event event) 
        { 
            published.add(event); 
        }
        @Override
        public void subscribe(String queue, String routingKey, MessageHandler<?> handler) { }
        @Override 
        public void close() { }
    }

    private final MutableTestClock clock = new MutableTestClock("2026-01-01T00:00:00Z");
    private final FakeProvider provider = new FakeProvider();
    private final RecordingBroker broker = new RecordingBroker();
    private final TrackedShowRepository repo = new TrackedShowRepository();
    private EpisodeTracker tracker;

    @BeforeEach
    void setUp() 
    {
        provider.episodes = List.of(
                new EpisodeInfo(10, 1, 1, "Old", "2025-01-01", "2025-01-01T00:00:00Z"),
                new EpisodeInfo(11, 1, 2, "Next", "2026-02-01", "2026-02-01T00:00:00Z"),
                new EpisodeInfo(12, 1, 3, "Unknown", "", null));
        tracker = new EpisodeTracker(provider, repo, broker, clock);
    }

    @Test
    void alreadyAiredEpisodesAreNotAnnounced() 
    {
        tracker.track(1, "Show");
        assertEquals(1, repo.find(1).orElseThrow().announcedCount());
        assertEquals(0, tracker.scanAll());
    }

    @Test
    void newlyAiredEpisodeIsPublishedOnce() 
    {
        tracker.track(1, "Show");
        clock.advance(Duration.ofDays(40));
        assertEquals(1, tracker.scanAll());
        assertEquals(0, tracker.scanAll());
        EpisodeAired e = (EpisodeAired) broker.published.get(0);
        assertEquals(11, e.episodeId());
        assertEquals("S1E2", e.label());
        assertEquals("Show", e.showName());
    }

    @Test
    void trackingTwiceKeepsOneEntry() 
    {
        tracker.track(1, "Show");
        tracker.track(1, "Show");
        assertEquals(1, repo.findAll().size());
    }

    @Test
    void providerOutageSkipsTheScanWithoutCrashing() 
    {
        tracker.track(1, "Show");
        provider.down = true;
        clock.advance(Duration.ofDays(40));
        assertEquals(0, tracker.scanAll());
        provider.down = false;
        assertEquals(1, tracker.scanAll(), "picked up on the next scan");
    }

    @Test
    void subscriptionCreatedEventStartsTracking() 
    {
        new SubscriptionCreatedHandler(tracker).handle(Json.write(
                new SubscriptionCreated("ev-1", "2026-01-01T00:00:00Z", 7, 1, "Show")));
        assertEquals("Show", repo.find(1).orElseThrow().name());
    }

    @Test
    void replayLatestRepublishesTheNewestAiredEpisode() 
    {
        tracker.track(1, "Show");
        assertEquals(1, tracker.replayLatest(1));
        assertEquals(10, ((EpisodeAired) broker.published.get(0)).episodeId());
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> tracker.replayLatest(2));
    }
}
