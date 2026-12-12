import java.util.List;
import java.util.Optional;

/** A ShowProvider whose answers and failures the test controls, and which counts calls. */
public class FakeProvider implements ShowProvider 
{
    public int calls;
    public boolean down;
    public List<EpisodeInfo> episodes = List.of();
    public final ShowInfo show = new ShowInfo(1, "Show", List.of("Drama"), "Running", "2020-01-01", "Net", "", null);

    private void call() 
    {
        calls++;
        if (down)
        {
            throw new ProviderUnavailableException("down", null);
        }
    }

    @Override
    public List<ShowInfo> search(String query) 
    {
        call();
        return List.of(show);
    }

    @Override
    public Optional<ShowInfo> show(int id) 
    {
        call();
        return id == 1 ? Optional.of(show) : Optional.empty();
    }

    @Override
    public Optional<List<EpisodeInfo>> episodes(int showId) 
    {
        call();
        return showId == 1 ? Optional.of(episodes) : Optional.empty();
    }
}
