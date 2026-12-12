import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Stands in for https://api.tvmaze.com during tests. It serves saved JSON in TVmaze's real format,
 * so the services' TVmaze code (HTTP call + JSON mapping) runs for real. It can also be switched
 * "down" to test failures.
 */
public final class FakeTvMaze implements AutoCloseable 
{

    private final HttpServer server;
    private volatile boolean down;
    private final AtomicInteger requests = new AtomicInteger();

    public FakeTvMaze() throws IOException 
    {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    public String url() 
    {
        return "http://localhost:" + server.getAddress().getPort();
    }

    public void setDown(boolean down) 
    {
        this.down = down;
    }

    public int requestCount() 
    {
        return requests.get();
    }

    private void handle(HttpExchange ex) throws IOException 
    {
        requests.incrementAndGet();
        String path = ex.getRequestURI().getPath();
        String query = ex.getRequestURI().getQuery();
        String resource = null;
        if (!down) 
        {
            if (path.equals("/search/shows")) 
            {
                resource = query != null && query.toLowerCase().contains("severance") ? "search-severance.json" : "[]";
            } 
            else if (path.equals("/shows/44933")) 
            {
                resource = "show-44933.json";
            } 
            else if (path.equals("/shows/44933/episodes")) {
                resource = "episodes-44933.json";
            }
        }
        int status = down ? 500 : resource == null ? 404 : 200;
        byte[] body;
        if ("[]".equals(resource)) 
        {
            body = "[]".getBytes();
        } 
        else if (resource != null) 
        {
            try (InputStream in = getClass().getResourceAsStream("/tvmaze/" + resource)) 
            {
                body = in.readAllBytes();
            }
        } 
        else 
        {
            body = "{\"name\":\"Not Found\",\"status\":404}".getBytes();
        }
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(status, body.length);
        try (OutputStream os = ex.getResponseBody()) 
        {
            os.write(body);
        }
    }

    @Override
    public void close() 
    {
        server.stop(0);
    }
}
