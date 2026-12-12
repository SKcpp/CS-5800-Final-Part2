/**
 * The REST API created (see docs/api.md):
 * <pre>
 * POST   /users                                 create a user
 * GET    /users                                 list users
 * GET    /users/{id}                            read a user
 * POST   /users/{id}/subscriptions  {showId}    follow a show
 * GET    /users/{id}/subscriptions              list followed shows
 * DELETE /users/{id}/subscriptions/{showId}     unfollow
 * </pre>
 */
public final class SubscriptionApi 
{

    record SubscribeRequest(Integer showId) { }

    private final SubscriptionManager manager;

    public SubscriptionApi(SubscriptionManager manager) 
    {
        this.manager = manager;
    }

    public RestServer start(int port) 
    {
        return RestServer.builder(port)
                .post("/users", req -> Response.created(manager.createUser(req.body(NewUserRequest.class))))
                .get("/users", req -> Response.ok(manager.users()))
                .get("/users/{id}", req -> Response.ok(manager.user(req.pathInt("id"))))
                .post("/users/{id}/subscriptions", req -> {
                    Integer showId = req.body(SubscribeRequest.class).showId();
                    if (showId == null) throw ApiException.badRequest("showId is required");
                    return Response.created(manager.subscribe(req.pathInt("id"), showId));
                })
                .get("/users/{id}/subscriptions", req -> Response.ok(manager.subscriptionsOf(req.pathInt("id"))))
                .delete("/users/{id}/subscriptions/{showId}", req -> {
                    manager.unsubscribe(req.pathInt("id"), req.pathInt("showId"));
                    return Response.noContent();
                })
                .start();
    }
}
