/** The external TV data source cannot be reached or returned an error. */
public class ProviderUnavailableException extends RuntimeException 
{
    public ProviderUnavailableException(String message, Throwable cause) 
    {
        super(message, cause);
    }
}
