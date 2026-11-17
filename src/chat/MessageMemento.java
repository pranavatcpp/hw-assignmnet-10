package chat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Immutable message state used to restore a history entry during undo. */
public final class MessageMemento {
    private final String sender;
    private final List<String> recipients;
    private final Instant timestamp;
    private final String content;

    MessageMemento(Message message) {
        this.sender = message.getSender();
        this.recipients = Collections.unmodifiableList(new ArrayList<>(message.getRecipients()));
        this.timestamp = message.getTimestamp();
        this.content = message.getContent();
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
}
