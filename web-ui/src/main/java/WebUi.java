/**
 * The web front end. It is a client of the system, not part of it: it owns no data and no business
 * rules, and only serves one page. The page's JavaScript calls the three services' public REST APIs
 * from the browser, exactly like curl or scripts/demo.sh do.
 */
public final class WebUi 
{

    private WebUi() { }

    public static RestServer start(int port) 
    {
        return RestServer.builder(port)
                .resource("/", "/web/index.html", "text/html; charset=utf-8")
                .resource("/index.html", "/web/index.html", "text/html; charset=utf-8")
                .start();
    }
}
