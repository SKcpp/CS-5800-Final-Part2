import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.HttpServer;

/** A tiny HTTP endpoint that records whatever is POSTed to it, to test the WEBHOOK channel. */
public final class WebhookReceiver implements AutoCloseable 
{

    private final HttpServer server;
    private final List<String> received = new CopyOnWriteArrayList<>();

    public WebhookReceiver() throws IOException 
    {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/hook", ex -> {
            received.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            ex.sendResponseHeaders(204, -1);
            ex.close();
        });
        server.start();
    }

    public String url() 
    {
        return "http://localhost:" + server.getAddress().getPort() + "/hook";
    }

    public List<String> received() 
    {
        return received;
    }

    @Override
    public void close() 
    {
        server.stop(0);
    }
}
