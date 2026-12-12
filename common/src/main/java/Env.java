/** Reads settings from environment variables, with defaults for running on a laptop. */
public final class Env 
{
    private Env() { }

    public static String get(String name, String fallback) 
    {
        String v = System.getenv(name);
        return v == null || v.isBlank() ? fallback : v;
    }

    public static int getInt(String name, int fallback) 
    {
        return Integer.parseInt(get(name, String.valueOf(fallback)));
    }
}
