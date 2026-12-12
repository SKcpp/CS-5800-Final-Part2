/** Read-only REST API: a user's inbox, and the simulated outgoing emails (for demos). */
public final class NotificationApi 
{

    private final InboxRepository inbox;
    private final EmailGateway email;

    public NotificationApi(InboxRepository inbox, EmailGateway email) 
    {
        this.inbox = inbox;
        this.email = email;
    }

    public RestServer start(int port) 
    {
        return RestServer.builder(port)
                .get("/users/{id}/notifications", req -> Response.ok(inbox.forUser(req.pathInt("id"))))
                .get("/emails", req -> Response.ok(email.sent()))
                .start();
    }
}
