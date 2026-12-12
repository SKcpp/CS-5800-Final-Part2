import java.util.Map;

/** What a route handler receives: path variables, query parameters and the raw body. */
public record Request(String method, String path, Map<String, String> pathParams,
                      Map<String, String> query, byte[] body) 
{

    public int pathInt(String name) 
    {
        try 
        {
            return Integer.parseInt(pathParams.get(name));
        } 
        catch (NumberFormatException e) 
        {
            throw ApiException.badRequest(name + " must be a number");
        }
    }

    public String query(String name) 
    {
        return query.get(name);
    }

    public <T> T body(Class<T> type) 
    {
        if (body.length == 0)
        {
            throw ApiException.badRequest("Request body is required");
        }
        try 
        {
            return Json.read(body, type);
        } 
        catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Invalid JSON body");
        }
    }
}
