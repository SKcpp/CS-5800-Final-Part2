import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Logger;

/** Logs and remembers each email instead of sending it, so demos and tests can see what would go out. */
public final class SimulatedEmailGateway implements EmailGateway 
{

    private static final Logger LOG = Logger.getLogger(SimulatedEmailGateway.class.getName());
    private final List<Email> sent = new CopyOnWriteArrayList<>();

    @Override
    public void send(Email email) 
    {
        LOG.info(() -> "[email] to " + email.to() + ": " + email.subject());
        sent.add(email);
    }

    @Override
    public List<Email> sent() 
    {
        return List.copyOf(sent);
    }
}
