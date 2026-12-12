import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

/** Caching Proxy and Circuit Breaker. */
class ResilienceTest 
{

    private final MutableTestClock clock = new MutableTestClock("2026-01-01T00:00:00Z");
    private final FakeProvider tvmaze = new FakeProvider();

    @Test
    void proxyAnswersFromCacheUntilTtlExpires() 
    {
        CachingShowProvider proxy = new CachingShowProvider(tvmaze, Duration.ofMinutes(10), clock);
        proxy.show(1);
        proxy.show(1);
        assertEquals(1, tvmaze.calls);
        clock.advance(Duration.ofMinutes(11));
        proxy.show(1);
        assertEquals(2, tvmaze.calls);
    }

    @Test
    void proxyServesStaleDataWhenProviderFails() 
    {
        CachingShowProvider proxy = new CachingShowProvider(tvmaze, Duration.ofMinutes(10), clock);
        proxy.search("x");                                   // warms the show cache
        clock.advance(Duration.ofHours(1));
        tvmaze.down = true;
        assertEquals("Show", proxy.show(1).orElseThrow().name());
        assertThrows(ProviderUnavailableException.class, () -> proxy.episodes(1), "nothing cached: error");
    }

    @Test
    void proxyDoesNotCacheMissingShows() 
    {
        CachingShowProvider proxy = new CachingShowProvider(tvmaze, Duration.ofMinutes(10), clock);
        assertTrue(proxy.show(2).isEmpty());
        assertTrue(proxy.show(2).isEmpty());
        assertEquals(2, tvmaze.calls);
    }

    @Test
    void breakerOpensAfterThresholdAndFailsFast() 
    {
        CircuitBreaker breaker = new CircuitBreaker(3, Duration.ofSeconds(30), clock);
        ResilientShowProvider resilient = new ResilientShowProvider(tvmaze, breaker);
        tvmaze.down = true;
        for (int i = 0; i < 3; i++) assertThrows(ProviderUnavailableException.class, () -> resilient.show(1));
        assertEquals(CircuitBreaker.State.OPEN, breaker.state());
        assertThrows(ProviderUnavailableException.class, () -> resilient.show(1));
        assertEquals(3, tvmaze.calls, "open circuit does not call the provider");
    }

    @Test
    void breakerHalfOpensThenClosesOnSuccess() 
    {
        CircuitBreaker breaker = new CircuitBreaker(1, Duration.ofSeconds(30), clock);
        ResilientShowProvider resilient = new ResilientShowProvider(tvmaze, breaker);
        tvmaze.down = true;
        assertThrows(ProviderUnavailableException.class, () -> resilient.show(1));
        clock.advance(Duration.ofSeconds(31));
        assertThrows(ProviderUnavailableException.class, () -> resilient.show(1));   // trial fails
        assertEquals(CircuitBreaker.State.OPEN, breaker.state());
        clock.advance(Duration.ofSeconds(31));
        tvmaze.down = false;
        assertTrue(resilient.show(1).isPresent());                                     // trial succeeds
        assertEquals(CircuitBreaker.State.CLOSED, breaker.state());
    }

    @Test
    void successResetsFailureCount() 
    {
        CircuitBreaker breaker = new CircuitBreaker(2, Duration.ofSeconds(30), clock);
        ResilientShowProvider resilient = new ResilientShowProvider(tvmaze, breaker);
        tvmaze.down = true;
        assertThrows(ProviderUnavailableException.class, () -> resilient.show(1));
        tvmaze.down = false;
        resilient.show(1);
        tvmaze.down = true;
        assertThrows(ProviderUnavailableException.class, () -> resilient.show(1));
        assertEquals(CircuitBreaker.State.CLOSED, breaker.state());
    }
}
