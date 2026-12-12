import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;

/**
 * RabbitMQ implementation: one durable topic exchange; each subscribing service declares its own
 * queue bound to the routing keys it cares about. Messages are persistent and acknowledged only
 * after the handler succeeds, so a crash mid-processing means redelivery, not loss.
 */
public final class RabbitMqBroker implements MessageBroker {

    private static final Logger LOG = Logger.getLogger(RabbitMqBroker.class.getName());

    /** @param temporaryQueues true for tests: queues disappear when the connection closes. */
    public record Settings(String host, int port, String exchange, String connectionName, boolean temporaryQueues) { }

    private final Settings settings;
    private final Connection connection;
    private final Channel publishChannel;

    public RabbitMqBroker(Settings settings) {
        this.settings = settings;
        this.connection = connectWithRetry(settings, 10);
        try {
            publishChannel = connection.createChannel();
            publishChannel.exchangeDeclare(settings.exchange(), "topic", true);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot declare exchange " + settings.exchange(), e);
        }
    }

    /** The broker may still be starting (e.g. under docker compose), so try a few times before giving up. */
    private static Connection connectWithRetry(Settings settings, int attempts) {
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(settings.host());
        factory.setPort(settings.port());
        factory.setAutomaticRecoveryEnabled(true);
        for (int i = 1; ; i++) {
            try {
                return factory.newConnection(settings.connectionName());
            } catch (IOException | TimeoutException e) {
                if (i >= attempts) {
                    throw new IllegalStateException("Cannot connect to RabbitMQ at " + settings.host() + ":"
                            + settings.port(), e);
                }
                LOG.info("RabbitMQ not ready (attempt " + i + "/" + attempts + "), retrying in 3s");
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Interrupted while connecting to RabbitMQ", ie);
                }
            }
        }
    }

    @Override
    public synchronized void publish(String routingKey, Event event) {
        AMQP.BasicProperties props = new AMQP.BasicProperties.Builder()
                .contentType("application/json")
                .deliveryMode(2)                       // persistent
                .messageId(event.eventId())
                .type(event.getClass().getSimpleName())
                .build();
        try {
            publishChannel.basicPublish(settings.exchange(), routingKey, props, Json.write(event));
        } catch (IOException e) {
            throw new UncheckedIOException("Publish to " + routingKey + " failed", e);
        }
    }

    @Override
    public void subscribe(String queue, String routingKey, MessageHandler<?> handler) 
    {
        try 
        {
            Channel channel = connection.createChannel();
            channel.basicQos(10);
            boolean temp = settings.temporaryQueues();
            // Real queues: durable, shared. Test queues: exclusive + auto-delete (RabbitMQ 4.x no longer
            // allows queues that are neither durable nor exclusive).
            channel.queueDeclare(queue, !temp, temp, temp, Map.of());
            channel.queueBind(queue, settings.exchange(), routingKey);
            channel.basicConsume(queue, false, (tag, delivery) -> {
                long deliveryTag = delivery.getEnvelope().getDeliveryTag();
                try 
                {
                    handler.handle(delivery.getBody());
                    channel.basicAck(deliveryTag, false);
                } 
                catch (RuntimeException e) 
                {
                    LOG.log(Level.WARNING, "Rejecting message on " + queue + ": " + e.getMessage(), e);
                    channel.basicNack(deliveryTag, false, false);
                }
            }, tag -> { });
        } 
        catch (IOException e) 
        {
            throw new UncheckedIOException("Subscribe " + queue + " failed", e);
        }
    }

    @Override
    public void close() 
    {
        try 
        {
            connection.close();
        } 
        catch (IOException | RuntimeException e) 
        {
            LOG.fine("Close: " + e.getMessage());
        }
    }
}
