import java.time.Instant;

/** One episode. airstamp is null when the air time is not known yet. */
public record EpisodeInfo(int id, int season, int number, String name, String airdate, String airstamp) 
{

    public boolean hasAiredBy(Instant now) 
    {
        return airstamp != null && !Instant.parse(airstamp).isAfter(now);
    }
}
