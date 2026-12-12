import java.time.Clock;
import java.time.ZoneOffset;

/** During the user's quiet hours (UTC), keep the alert in the inbox without pushing it. Handles windows past midnight. */
public final class QuietHoursFilter extends NotificationFilter 
{

    private final Clock clock;

    public QuietHoursFilter(Clock clock) 
    {
        this.clock = clock;
    }

    @Override
    protected Decision check(NotificationRequested r) 
    {
        return isQuiet(clock.instant().atZone(ZoneOffset.UTC).getHour(), r.quietHoursStart(), r.quietHoursEnd())
                ? Decision.INBOX_ONLY : Decision.CONTINUE;
    }

    static boolean isQuiet(int hour, int start, int end) 
    {
        if (start == end) return false;
        return start < end ? hour >= start && hour < end : hour >= start || hour < end;
    }
}
