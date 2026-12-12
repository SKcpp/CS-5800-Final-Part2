import java.util.List;

/** Sends email. The coursework version only records the email; a real one would use SMTP or an email API. */
public interface EmailGateway 
{

    record Email(String to, String subject, String body) { }

    void send(Email email);

    List<Email> sent();
}
