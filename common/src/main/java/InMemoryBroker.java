import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Broker for tests and local experiments. Behaves like RabbitMQ where it matters: events are
 * serialised to JSON bytes (so contracts are really tested) and delivered asynchronously on
 * a separate thread per queue; a queue subscribed twice shares the messages.
 */
public final class InMemoryBroker implements MessageBroker 
{

    private static final Logger LOG = Logger.getLogger(InMemoryBroker.class.getName());

    private record Queue(String name, ExecutorService worker, List<MessageHandler<?>> handlers) { }

    private final Map<String, List<Queue>> bindings = new ConcurrentHashMap<>();
    private final Map<String, Queue> queues = new ConcurrentHashMap<>();

    @Override
    public void publish(String routingKey, Event event) 
    {
        byte[] body = Json.write(event);
        for (Queue q : bindings.getOrDefault(routingKey, List.of())) 
            {
            q.worker().submit(() -> {
                MessageHandler<?> handler = q.handlers().get(0);
                try 
                {
                    handler.handle(body);
                }
                catch (RuntimeException e) 
                {
                    LOG.log(Level.WARNING, "Handler on " + q.name() + " failed: " + e.getMessage(), e);
                }
            });
        }
    }

    @Override
    public void subscribe(String queue, String routingKey, MessageHandler<?> handler) 
    {
        Queue q = queues.computeIfAbsent(queue,
                n -> new Queue(n, Executors.newSingleThreadExecutor(), new CopyOnWriteArrayList<>()));
        q.handlers().add(handler);
        List<Queue> bound = bindings.computeIfAbsent(routingKey, k -> new CopyOnWriteArrayList<>());
        if (!bound.contains(q))
        {
            bound.add(q);
        }
    }

    @Override
    public void close() 
    {
        queues.values().forEach(q -> q.worker().shutdownNow());
    }
}
