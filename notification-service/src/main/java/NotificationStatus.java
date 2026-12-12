public enum NotificationStatus 
{
    /** Pushed through the user's channel (or in-app only, if that is their channel). */
    DELIVERED,
    /** Kept in the inbox without a push, e.g. during quiet hours. */
    SILENT,
    /** The channel could not deliver (e.g. webhook down); still in the inbox. */
    FAILED
}
