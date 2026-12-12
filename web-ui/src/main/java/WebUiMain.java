public final class WebUiMain 
{
    private WebUiMain() { }

    public static void main(String[] args) 
    {
        RestServer server = WebUi.start(Env.getInt("PORT", 8080));
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
        System.out.println("web-ui listening on port " + server.port() + "  ->  open http://localhost:" + server.port());
    }
}
