/**
 * STRATEGY pattern.
 * One interchangeable algorithm per way of reaching a user. The handler does not know whether it
 * is sending an email or calling a webhook; it asks the factory for the user's strategy and calls
 * {@link #deliver}.
 */
public interface DeliveryChannel 
{

    ChannelType type();

    /** Returns true if delivered, false if the channel failed. */
    boolean deliver(NotificationRequested request, String message);
}
