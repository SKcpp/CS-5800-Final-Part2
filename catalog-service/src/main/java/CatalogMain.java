import java.time.Clock;
import java.time.Duration;

public final class CatalogMain 
{
    private CatalogMain() { }

    public static void main(String[] args) 
    {
        RabbitMqBroker broker = new RabbitMqBroker(new RabbitMqBroker.Settings(
                Env.get("RABBITMQ_HOST", "localhost"), Env.getInt("RABBITMQ_PORT", 5672),
                Topics.EXCHANGE, "catalog-service", false));
        CatalogService.Config config = new CatalogService.Config(
                Env.getInt("PORT", 8081),
                Env.get("TVMAZE_URL", "https://api.tvmaze.com"),
                Duration.ofMinutes(10), 3, Duration.ofSeconds(30),
                Env.getInt("SCAN_INTERVAL_SECONDS", 900), "");
        CatalogService service = new CatalogService(config, broker, Clock.systemUTC());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            service.close();
            broker.close();
        }));
        System.out.println("catalog-service listening on port " + service.port());
    }
}
