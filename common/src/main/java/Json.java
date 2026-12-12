import java.io.IOException;
import java.io.UncheckedIOException;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

/** One shared, consistently configured JSON mapper for every service. */
public final class Json 
{

    public static final ObjectMapper MAPPER = new ObjectMapper()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    private Json() { }

    public static byte[] write(Object value) 
    {
        try 
        {
            return MAPPER.writeValueAsBytes(value);
        } 
        catch (IOException e) 
        {
            throw new UncheckedIOException(e);
        }
    }

    public static <T> T read(byte[] json, Class<T> type) 
    {
        try 
        {
            return MAPPER.readValue(json, type);
        } 
        catch (IOException e) 
        {
            throw new IllegalArgumentException("Invalid JSON for " + type.getSimpleName() + ": " + e.getMessage(), e);
        }
    }
}
