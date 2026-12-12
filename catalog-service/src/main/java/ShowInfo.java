import java.util.List;

/** A TV show as ShowPulse describes it. This is also the JSON returned by the catalog REST API. */
public record ShowInfo(int id, String name, List<String> genres, String status, String premiered,
                       String network, String summary, String imageUrl) 
{
    public ShowInfo 
    {
        genres = genres == null ? List.of() : List.copyOf(genres);
    }
}
