/** The JSON body of POST /users. {@link #toUser(int)} validates it. */
public record NewUserRequest(String name, String email, String channel, String webhookUrl,
                             Integer quietHoursStart, Integer quietHoursEnd) 
{

    public User toUser(int id) 
    {
        if (name == null || name.isBlank())
        {
            throw new IllegalArgumentException("name is required");
        }
        ChannelType type = ChannelType.parse(channel);
        if (type == ChannelType.EMAIL && blank(email)) 
        {
            throw new IllegalArgumentException("email is required for the EMAIL channel");
        }
        if (type == ChannelType.WEBHOOK && blank(webhookUrl)) 
        {
            throw new IllegalArgumentException("webhookUrl is required for the WEBHOOK channel");
        }
        int start = hour(quietHoursStart);
        int end = hour(quietHoursEnd);
        return new User(id, name.trim(), blank(email) ? null : email.trim(), type,
                blank(webhookUrl) ? null : webhookUrl.trim(), start, end);
    }

    private static boolean blank(String s) 
    {
        return s == null || s.isBlank();
    }

    private static int hour(Integer h) 
    {
        if (h == null) return 0;
        if (h < 0 || h > 23) throw new IllegalArgumentException("quiet hours must be between 0 and 23");
        return h;
    }
}