import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/** POSTs {"text": message} to the user's URL (the format Slack and Discord incoming webhooks accept). */
public final class WebhookChannel implements DeliveryChannel 
{

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    @Override
    public ChannelType type() 
    {
        return ChannelType.WEBHOOK;
    }

    @Override
    public boolean deliver(NotificationRequested r, String message) 
    {
        try 
        {
            HttpRequest req = HttpRequest.newBuilder(URI.create(r.webhookUrl()))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(Json.write(Map.of("text", message))))
                    .build();
            return http.send(req, HttpResponse.BodyHandlers.discarding()).statusCode() < 300;
        } 
        catch (IOException | IllegalArgumentException e) 
        {
            return false;
        } 
        catch (InterruptedException e) 
        {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
