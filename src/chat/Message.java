package chat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Message data; user names identify the sender and recipients. */
public final class Message {
    private final String sender;
    private final List<String> recipients;
    private final Instant timestamp;
    private final String content;

    public Message(String sender, List<String> recipients, Instant timestamp, String content) {
        this.sender = requireUserName(sender);
        Objects.requireNonNull(recipients, "Recipients must not be null.");
        if (recipients.isEmpty()) {
            throw new IllegalArgumentException("A message must have at least one recipient.");
        }
        List<String> recipientCopy = new ArrayList<>();
        for (String recipient : recipients) {
            recipientCopy.add(requireUserName(recipient));
        }
        this.recipients = Collections.unmodifiableList(recipientCopy);
        this.timestamp = Objects.requireNonNull(timestamp, "Timestamp must not be null.");
        this.content = Objects.requireNonNull(content, "Content must not be null.");
    }

    private static String requireUserName(String name) {
        Objects.requireNonNull(name, "User name must not be null.");
        if (name.trim().isEmpty()) {
            throw new IllegalArgumentException("User name must not be blank.");
        }
        return name;
    }

    public String getSender() {
        return sender;
    }

    public List<String> getRecipients() {
        return recipients;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getContent() {
        return content;
    }

    public MessageMemento createMemento() {
        return new MessageMemento(this);
    }

    /** Restores a new message so copies already delivered to other users stay unchanged. */
    public static Message fromMemento(MessageMemento memento) {
        Objects.requireNonNull(memento, "Memento must not be null.");
        return new Message(memento.getSender(), memento.getRecipients(),
                memento.getTimestamp(), memento.getContent());
    }

    @Override
    public String toString() {
        return "[" + timestamp + "] " + sender + " -> " + recipients + ": " + content;
    }
}
