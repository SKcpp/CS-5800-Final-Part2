public final class EmailChannel implements DeliveryChannel 
{

    private final EmailGateway gateway;

    public EmailChannel(EmailGateway gateway) 
    {
        this.gateway = gateway;
    }

    @Override
    public ChannelType type() 
    {
        return ChannelType.EMAIL;
    }

    @Override
    public boolean deliver(NotificationRequested r, String message) 
    {
        gateway.send(new EmailGateway.Email(r.email(),
                "New episode: " + r.episode().showName() + " " + r.episode().label(), message));
        return true;
    }
}
