import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * FACTORY pattern.
 * Returns the delivery strategy for a channel type. It is the only place that knows which class
 * serves which type; adding SMS means one new class and one entry in the list passed in here.
 */
public final class DeliveryChannelFactory 
{

    private final Map<ChannelType, DeliveryChannel> channels = new EnumMap<>(ChannelType.class);

    public DeliveryChannelFactory(List<DeliveryChannel> available) 
    {
        available.forEach(c -> channels.put(c.type(), c));
    }

    public DeliveryChannel forType(ChannelType type) 
    {
        DeliveryChannel channel = channels.get(type);
        if (channel == null) throw new IllegalArgumentException("No delivery channel for " + type);
        return channel;
    }

    /** The standard set of channels. */
    public static DeliveryChannelFactory standard(EmailGateway email) 
    {
        return new DeliveryChannelFactory(List.of(new InAppChannel(), new EmailChannel(email), new WebhookChannel()));
    }
}
