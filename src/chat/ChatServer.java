package chat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Mediates registration and message delivery for a single-threaded chat. */
public final class ChatServer {
    private final Map<String, User> users = new LinkedHashMap<>();

    public void registerUser(User user) {
        Objects.requireNonNull(user, "User must not be null.");
        if (user.getServer() != this) {
            throw new IllegalArgumentException("User belongs to another chat server.");
        }
        if (users.containsKey(user.getName())) {
            throw new IllegalArgumentException("User name is already registered: " + user.getName());
        }
        users.put(user.getName(), user);
    }

    public void unregisterUser(User user) {
        requireRegistered(user);
        users.remove(user.getName());
    }

    /** Validates every recipient before changing any history. */
    public void sendMessage(User sender, List<String> recipients, String content) {
        requireRegistered(sender);
        Objects.requireNonNull(recipients, "Recipients must not be null.");
        // Deliver once per recipient, retaining the requested order.
        List<String> uniqueRecipients = new ArrayList<>(new LinkedHashSet<>(recipients));
        Message message = new Message(sender.getName(), uniqueRecipients, Instant.now(), content);
        for (String recipient : message.getRecipients()) {
            if (!users.containsKey(recipient)) {
                throw new IllegalArgumentException("Recipient is not registered: " + recipient);
            }
        }

        sender.recordSentMessage(message);
        for (String recipient : message.getRecipients()) {
            User receiver = users.get(recipient);
            // A message addressed to its sender already appears in their history.
            if (receiver != sender) {
                receiver.receiveMessage(message);
            }
        }
    }

    private void requireRegistered(User user) {
        Objects.requireNonNull(user, "User must not be null.");
        if (users.get(user.getName()) != user) {
            throw new IllegalStateException("User is not registered with this server: " + user.getName());
        }
    }
}
