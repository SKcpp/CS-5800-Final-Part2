import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;

/**
 * CIRCUIT BREAKER (a distributed-systems pattern, not one of the GoF patterns; used by the
 * {@link ResilientShowProvider} decorator).
 * After {@code failureThreshold} failures in a row the circuit OPENS: calls fail immediately for
 * {@code openFor}, without contacting the remote service. That protects TVmaze (no hammering while it
 * is down) and us (no threads stuck waiting on timeouts). Then it goes HALF_OPEN: one trial call is
 * let through; success CLOSES the circuit, failure opens it again.
 */
public final class CircuitBreaker 
{

    public enum State 
    { 
        CLOSED, 
        OPEN, 
        HALF_OPEN 
    }

    private final int failureThreshold;
    private final Duration openFor;
    private final Clock clock;
    private State state = State.CLOSED;
    private int consecutiveFailures;
    private Instant openedAt;

    public CircuitBreaker(int failureThreshold, Duration openFor, Clock clock) 
    {
        this.failureThreshold = failureThreshold;
        this.openFor = openFor;
        this.clock = clock;
    }

    public <T> T call(Supplier<T> action) 
    {
        synchronized (this) 
        {
            if (state == State.OPEN) 
            {
                if (clock.instant().isBefore(openedAt.plus(openFor))) 
                {
                    throw new ProviderUnavailableException("Circuit open: TV data provider recently failing", null);
                }
                state = State.HALF_OPEN;
            }
        }
        try 
        {
            T result = action.get();
            onSuccess();
            return result;
        } 
        catch (ProviderUnavailableException e) 
        {
            onFailure();
            throw e;
        }
    }

    private synchronized void onSuccess() 
    {
        consecutiveFailures = 0;
        state = State.CLOSED;
    }

    private synchronized void onFailure() 
    {
        consecutiveFailures++;
        if (state == State.HALF_OPEN || consecutiveFailures >= failureThreshold) 
        {
            state = State.OPEN;
            openedAt = clock.instant();
        }
    }

    public synchronized State state() 
    {
        return state;
    }
}
