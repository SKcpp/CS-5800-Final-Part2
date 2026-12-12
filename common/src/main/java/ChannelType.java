import java.util.Locale;

/** How a user wants to be alerted. Chosen in subscription-service, carried out in notification-service. */
public enum ChannelType 
{
    IN_APP, 
    EMAIL, 
    WEBHOOK;

    public static ChannelType parse(String text) 
    {
        if (text == null || text.isBlank())
        {
            return IN_APP;
        }
        try 
        {
            return valueOf(text.trim().toUpperCase(Locale.ROOT));
        } 
        catch (IllegalArgumentException e) 
        {
            throw new IllegalArgumentException("channel must be IN_APP, EMAIL or WEBHOOK");
        }
    }
}
