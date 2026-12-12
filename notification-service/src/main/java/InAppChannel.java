/** In-app users read their inbox through the API, so there is nothing extra to push. */
public final class InAppChannel implements DeliveryChannel 
{

    @Override
    public ChannelType type() 
    {
        return ChannelType.IN_APP;
    }

    @Override
    public boolean deliver(NotificationRequested request, String message) 
    {
        return true;
    }
}
