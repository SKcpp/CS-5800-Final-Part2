/**
 * OBSERVER pattern, as publish/subscribe across services.
 * Services publish events to a routing key without knowing who listens, and subscribe handlers
 * to routing keys without knowing who publishes. RabbitMQ does the delivery in production
 * ({@link RabbitMqBroker}); {@link InMemoryBroker} does it inside one JVM for tests.
 */
public interface MessageBroker extends AutoCloseable 
{

    void publish(String routingKey, Event event);

    /**
     * @param queue name of this service's queue; each service has its own, so every service gets
     *              its own copy of each event, while several instances of one service share the work.
     */
    void subscribe(String queue, String routingKey, MessageHandler<?> handler);

    @Override
    void close();
}
