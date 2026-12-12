import org.junit.jupiter.api.Assumptions;

/**
 * The same scenarios as {@link ShowPulseAcceptanceTest}, but every message travels through a real
 * RabbitMQ broker. Skipped (not failed) if RabbitMQ is not running: start it with
 * {@code docker compose up -d rabbitmq}.
 */
class ShowPulseRabbitMqAcceptanceTest extends ShowPulseAcceptanceTest 
{

    @Override
    protected ShowPulseSystem createSystem() throws Exception 
    {
        Assumptions.assumeTrue(ShowPulseSystem.rabbitAvailable(),
                "RabbitMQ is not running on " + ShowPulseSystem.rabbitHost() + ":" + ShowPulseSystem.rabbitPort());
        return new ShowPulseSystem(true);
    }
}
