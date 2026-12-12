/** What a filter decides about a notification request. */
public enum Decision 
{
    /** No objection: ask the next filter. */
    CONTINUE,
    /** Store it and push it through the user's channel. */
    DELIVER,
    /** Store it in the inbox but do not push it. */
    INBOX_ONLY,
    /** Throw it away. */
    DROP
}
