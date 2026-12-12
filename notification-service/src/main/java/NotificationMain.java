import java.time.Clock;

public final class NotificationMain 
{
    private NotificationMain() { }

    public static void main(String[] args) 
    {
        RabbitMqBroker broker = new RabbitMqBroker(new RabbitMqBroker.Settings(
                Env.get("RABBITMQ_HOST", "localhost"), Env.getInt("RABBITMQ_PORT", 5672),
                Topics.EXCHANGE, "notification-service", false));
        NotificationService service = new NotificationService(
                new NotificationService.Config(Env.getInt("PORT", 8083), ""), broker, Clock.systemUTC());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            service.close();
            broker.close();
        }));
        System.out.println("notification-service listening on port " + service.port());
    }
}
