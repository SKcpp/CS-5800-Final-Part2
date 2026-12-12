import java.util.Optional;

/**
 * The one synchronous call this service makes to another: "does this show exist, and what is it called?"
 * It is synchronous because the user is waiting for the answer to POST /subscriptions.
 */
public interface CatalogClient 
{

    /** Empty if the show does not exist. Throws {@link CatalogUnavailableException} if the catalog cannot answer. */
    Optional<String> showName(int showId);

    class CatalogUnavailableException extends RuntimeException 
    {
        public CatalogUnavailableException(String message) 
        {
            super(message);
        }
    }
}
