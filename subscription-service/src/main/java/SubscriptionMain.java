import java.time.Clock;

public final class SubscriptionMain 
{
    private SubscriptionMain() { }

    public static void main(String[] args) 
    {
        RabbitMqBroker broker = new RabbitMqBroker(new RabbitMqBroker.Settings(
                Env.get("RABBITMQ_HOST", "localhost"), Env.getInt("RABBITMQ_PORT", 5672),
                Topics.EXCHANGE, "subscription-service", false));
        SubscriptionService service = new SubscriptionService(new SubscriptionService.Config(
                Env.getInt("PORT", 8082), Env.get("CATALOG_URL", "http://localhost:8081"), ""),
                broker, Clock.systemUTC());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            service.close();
            broker.close();
        }));
        System.out.println("subscription-service listening on port " + service.port());
    }
}
