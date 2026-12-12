import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

/** Template Method message handler + publish/subscribe broker. */
class MessagingTest 
{

    static EpisodeAired episode(String id) 
    {
        return new EpisodeAired(id, "2026-12-20T00:00:00Z", 1, "Show", 10, 2, 3, "Ep", "2026-12-20T00:00:00Z");
    }

    static class Recording extends MessageHandler<EpisodeAired> 
    {
        final List<String> seen = new CopyOnWriteArrayList<>();
        int failuresLeft;
        CountDownLatch latch = new CountDownLatch(1);

        Recording() 
        {
            super(EpisodeAired.class);
        }

        @Override
        protected void process(EpisodeAired e) 
        {
            if (failuresLeft-- > 0)
            {
                throw new IllegalStateException("temporary failure");
            }
            seen.add(e.eventId());
            latch.countDown();
        }
    }

    @Test
    void handlerProcessesEachEventIdOnce() 
    {
        Recording h = new Recording();
        byte[] json = Json.write(episode("e-1"));
        h.handle(json);
        h.handle(json);                                   // redelivery
        assertEquals(List.of("e-1"), h.seen);
    }

    @Test
    void failedEventCanBeRetried() 
    {
        Recording h = new Recording();
        h.failuresLeft = 1;
        byte[] json = Json.write(episode("e-2"));
        assertThrows(IllegalStateException.class, () -> h.handle(json));
        h.handle(json);
        assertEquals(List.of("e-2"), h.seen);
    }

    @Test
    void invalidMessagesAreRejected() 
    {
        Recording h = new Recording();
        assertThrows(IllegalArgumentException.class, () -> h.handle("{nope".getBytes()));
        assertThrows(IllegalArgumentException.class, () -> h.handle(Json.write(episode(null))));
        assertTrue(h.seen.isEmpty());
    }

    @Test
    void everyQueueGetsItsOwnCopy() throws Exception 
    {
        try (InMemoryBroker broker = new InMemoryBroker()) 
        {
            Recording a = new Recording();
            Recording b = new Recording();
            Recording other = new Recording();
            broker.subscribe("service-a", "episode.aired", a);
            broker.subscribe("service-b", "episode.aired", b);
            broker.subscribe("service-c", "something.else", other);
            broker.publish("episode.aired", episode("e-3"));
            assertTrue(a.latch.await(2, TimeUnit.SECONDS));
            assertTrue(b.latch.await(2, TimeUnit.SECONDS));
            assertEquals(1, a.seen.size());
            assertTrue(other.seen.isEmpty());
        }
    }

    @Test
    void episodeLabel() 
    {
        assertEquals("S2E3", episode("x").label());
    }
}
