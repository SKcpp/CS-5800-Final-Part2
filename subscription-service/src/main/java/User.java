/** A ShowPulse user and how they want to be alerted. Quiet hours are UTC hours; start == end means none. */
public record User(int id, String name, String email, ChannelType channel, String webhookUrl,
                   int quietHoursStart, int quietHoursEnd) { }
