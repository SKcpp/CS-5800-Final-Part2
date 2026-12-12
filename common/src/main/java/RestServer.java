import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * A small REST server on top of the JDK's built-in HTTP server.
 *
 * BUILDER pattern: routes are declared one by one and the server is created by {@link Builder#start()}:
 * <pre>
 * RestServer server = RestServer.builder(8081)
 *         .get("/shows/{id}", req -> Response.ok(catalog.show(req.pathInt("id"))))
 *         .post("/admin/scan", req -> Response.ok(tracker.scanAll()))
 *         .start();
 * </pre>
 * It replaces v1's single handle() method per service, which matched paths with a long
 * if/else chain and repeated the JSON and error handling in each service.
 */
public final class RestServer implements AutoCloseable 
{

    private static final Logger LOG = Logger.getLogger(RestServer.class.getName());

    private record Route(String method, String[] segments, Function<Request, Response> handler) { }

    private final HttpServer server;
    private final ExecutorService executor;
    private final List<Route> routes;

    private RestServer(int port, List<Route> routes) 
    {
        this.routes = List.copyOf(routes);
        try 
        {
            server = HttpServer.create(new InetSocketAddress(port), 0);
        } 
        catch (IOException e) 
        {
            throw new UncheckedIOException("Cannot listen on port " + port, e);
        }
        executor = Executors.newFixedThreadPool(8);
        server.setExecutor(executor);
        server.createContext("/", this::dispatch);
        server.start();
    }

    public static Builder builder(int port) 
    {
        return new Builder(port);
    }

    public int port() 
    {
        return server.getAddress().getPort();
    }

    @Override
    public void close() 
    {
        server.stop(0);
        executor.shutdownNow();
    }

    private void dispatch(HttpExchange ex) throws IOException
    {
        // CORS: the web UI (another port) may call every service from the browser.
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        if (ex.getRequestMethod().equals("OPTIONS"))
        {
            ex.sendResponseHeaders(204, -1);
            ex.close();
            return;
        }
        Response response;
        try
        {
            response = route(ex);
        } 
        catch (ApiException e) 
        {
            response = new Response(e.status(), Map.of("error", e.getMessage()));
        } 
        catch (RuntimeException e) 
        {
            LOG.log(Level.SEVERE, "Unhandled error for " + ex.getRequestURI(), e);
            response = new Response(500, Map.of("error", "Internal error"));
        }
        write(ex, response);
    }

    private Response route(HttpExchange ex) throws IOException 
    {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();
        String[] actual = split(path);
        boolean pathMatched = false;
        for (Route r : routes) 
        {
            Map<String, String> params = match(r.segments(), actual);
            if (params == null) continue;
            pathMatched = true;
            if (!r.method().equals(method))
            {
                continue;
            }
            Request req = new Request(method, path, params, query(ex.getRequestURI().getRawQuery()),
                    ex.getRequestBody().readAllBytes());
            return r.handler().apply(req);
        }
        if (pathMatched)
        {
            throw new ApiException(405, "Method " + method + " not allowed on " + path);
        }
        throw ApiException.notFound("No route for " + method + " " + path);
    }

    /** Returns path variables if the template matches, otherwise null. "{id}" matches any one segment. */
    private static Map<String, String> match(String[] template, String[] actual) 
    {
        if (template.length != actual.length)
        {
            return null;
        }
        Map<String, String> params = new HashMap<>();
        for (int i = 0; i < template.length; i++) 
        {
            String t = template[i];
            if (t.startsWith("{") && t.endsWith("}")) 
            {
                params.put(t.substring(1, t.length() - 1), actual[i]);
            } 
            else if (!t.equals(actual[i])) 
            {
                return null;
            }
        }
        return params;
    }

    private static String[] split(String path) 
    {
        String trimmed = path.replaceAll("^/+|/+$", "");
        return trimmed.isEmpty() ? new String[0] : trimmed.split("/");
    }

    private static Map<String, String> query(String raw) 
    {
        Map<String, String> out = new HashMap<>();
        if (raw == null || raw.isEmpty())
        {
            return out;
        }
        for (String pair : raw.split("&")) 
        {
            String[] kv = pair.split("=", 2);
            out.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                    kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "");
        }
        return out;
    }

    private static void write(HttpExchange ex, Response response) throws IOException 
    {
        if (response.body() == null) 
        {
            ex.sendResponseHeaders(response.status(), -1);
            ex.close();
            return;
        }
        byte[] bytes;
        if (response.body() instanceof Response.Raw raw)
        {
            bytes = raw.bytes();
            ex.getResponseHeaders().set("Content-Type", raw.contentType());
        }
        else
        {
            bytes = Json.write(response.body());
            ex.getResponseHeaders().set("Content-Type", "application/json");
        }
        ex.sendResponseHeaders(response.status(), bytes.length);
        try (OutputStream os = ex.getResponseBody()) 
        {
            os.write(bytes);
        }
    }

    /** Collects routes, then starts the server. */
    public static final class Builder 
    {
        private final int port;
        private final List<Route> routes = new ArrayList<>();

        private Builder(int port) 
        {
            this.port = port;
            get("/health", req -> Response.ok(Map.of("status", "UP")));
        }

        public Builder get(String path, Function<Request, Response> handler) 
        {
            return route("GET", path, handler);
        }

        public Builder post(String path, Function<Request, Response> handler) 
        {
            return route("POST", path, handler);
        }

        public Builder delete(String path, Function<Request, Response> handler) 
        {
            return route("DELETE", path, handler);
        }

        /** Serves a file from the classpath (e.g. "/web/index.html") at a GET path. */
        public Builder resource(String path, String classpathFile, String contentType) 
        {
            return get(path, req -> 
                {
                try (java.io.InputStream in = RestServer.class.getResourceAsStream(classpathFile)) 
                {
                    if (in == null) throw ApiException.notFound("Missing resource " + classpathFile);
                    return Response.raw(in.readAllBytes(), contentType);
                } 
                catch (IOException e) 
                {
                    throw new java.io.UncheckedIOException(e);
                }
            });
        }

        private Builder route(String method, String path, Function<Request, Response> handler) 
        {
            routes.add(new Route(method, split(path), handler));
            return this;
        }

        public RestServer start() 
        {
            return new RestServer(port, routes);
        }
    }
}
