package chat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Stores one user's sent and received messages in insertion order. */
public final class ChatHistory {
    private final String owner;
    private final List<Message> messages = new ArrayList<>();

    public ChatHistory(String owner) {
        this.owner = Objects.requireNonNull(owner, "History owner must not be null.");
        if (owner.trim().isEmpty()) {
            throw new IllegalArgumentException("History owner must not be blank.");
        }
    }

    public void addMessage(Message message) {
        messages.add(Objects.requireNonNull(message, "Message must not be null."));
    }

    /** Returns the most recently added message sent by the owner, or null if none exists. */
    public Message getLastSentMessage() {
        for (int i = messages.size() - 1; i >= 0; i--) {
            Message message = messages.get(i);
            if (owner.equals(message.getSender())) {
                return message;
            }
        }
        return null;
    }

    /** Returns a read-only copy so callers cannot add or remove history entries. */
    public List<Message> getMessages() {
        return Collections.unmodifiableList(new ArrayList<>(messages));
    }
}
