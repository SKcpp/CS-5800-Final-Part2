/**
 * What a route handler returns: a status and an object that is written as JSON (or nothing).
 * A {@link Raw} body is sent as-is, e.g. the web UI's HTML page.
 */
public record Response(int status, Object body) 
{

    /** Bytes sent unchanged with their own content type (not turned into JSON). */
    public record Raw(byte[] bytes, String contentType) { }

    public static Response raw(byte[] bytes, String contentType) 
    {
        return new Response(200, new Raw(bytes, contentType));
    }

    public static Response ok(Object body) 
    {
        return new Response(200, body);
    }

    public static Response created(Object body) 
    {
        return new Response(201, body);
    }

    public static Response noContent() 
    {
        return new Response(204, null);
    }
}
