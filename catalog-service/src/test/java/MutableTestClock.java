import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

public class MutableTestClock extends Clock 
{
    private Instant now;

    public MutableTestClock(String start) 
    {
        now = Instant.parse(start);
    }

    public void advance(Duration d) 
    {
        now = now.plus(d);
    }

    @Override 
    public ZoneId getZone() 
    { 
        return ZoneOffset.UTC; 
    }

    @Override 
    public Clock withZone(ZoneId zone) 
    { 
        return this; 
    }

    @Override 
    public Instant instant() 
    { 
        return now; 
    }
}
