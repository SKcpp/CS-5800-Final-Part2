/** catalog-service -> subscription-service: "a tracked show has a newly aired episode". */
public record EpisodeAired(String eventId, String occurredAt, int showId, String showName, int episodeId,
                           int season, int number, String episodeName, String airstamp) implements Event 
{

    /** e.g. "S2E3" */
    public String label() 
    {
        return "S" + season + "E" + number;
    }
}
