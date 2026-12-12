import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** A show someone follows, and which of its episodes have already been announced. */
public final class TrackedShow 
{

    private final int showId;
    private final String name;
    private final Set<Integer> announcedEpisodeIds = ConcurrentHashMap.newKeySet();

    public TrackedShow(int showId, String name) 
    {
        this.showId = showId;
        this.name = name;
    }

    /** Returns true the first time it is called for an episode. */
    public boolean markAnnounced(int episodeId) 
    {
        return announcedEpisodeIds.add(episodeId);
    }

    public int showId() 
    { 
        return showId; 
    }

    public String name() 
    { 
        return name; 
    }
    
    public int announcedCount() 
    { 
        return announcedEpisodeIds.size(); 
    }
}
