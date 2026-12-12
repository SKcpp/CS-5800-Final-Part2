import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.sun.net.httpserver.HttpServer;

/** Serves fixed JSON per path; 404 for anything else. */
public class StubServer implements AutoCloseable 
{
    private final HttpServer server;
    private final Map<String, String> bodies = new ConcurrentHashMap<>();

    public StubServer() throws IOException 
    {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", ex -> {
            String body = bodies.get(ex.getRequestURI().getPath());
            byte[] bytes = (body == null ? "{}" : body).getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(body == null ? 404 : 200, bytes.length);
            try (OutputStream os = ex.getResponseBody()) 
            {
                os.write(bytes);
            }
        });
        server.start();
    }

    public StubServer on(String path, String json) 
    {
        bodies.put(path, json);
        return this;
    }

    public String url() 
    {
        return "http://localhost:" + server.getAddress().getPort();
    }

    @Override
    public void close() 
    {
        server.stop(0);
    }
}
