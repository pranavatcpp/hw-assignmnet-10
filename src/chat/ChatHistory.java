package chat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/** Stores one user's sent and received messages in insertion order. */
public final class ChatHistory implements IterableByUser {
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

    /** Searches the current history snapshot by exact, case-sensitive user name. */
    @Override
    public Iterator<Message> iterator(User userToSearchWith) {
        return new searchMessagesByUser(this, userToSearchWith);
    }

    /** Captures the history before a send; the caller keeps these mementos for undo. */
    List<MessageMemento> createSnapshot() {
        List<MessageMemento> snapshot = new ArrayList<>();
        for (Message message : messages) {
            snapshot.add(message.createMemento());
        }
        return Collections.unmodifiableList(snapshot);
    }

    /** Restores the checkpoint without discarding messages received after it was saved. */
    void restoreSnapshot(List<MessageMemento> snapshot) {
        List<Message> restored = new ArrayList<>();
        for (MessageMemento memento : snapshot) {
            restored.add(Message.fromMemento(memento));
        }
        // The saved history is the prefix before the send being undone. Subsequent
        // incoming messages are independent of that send and must remain visible.
        for (int i = snapshot.size(); i < messages.size(); i++) {
            Message message = messages.get(i);
            if (!owner.equals(message.getSender())) {
                restored.add(message);
            }
        }
        messages.clear();
        messages.addAll(restored);
    }
}
