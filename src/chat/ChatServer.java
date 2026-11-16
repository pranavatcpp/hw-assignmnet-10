package chat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Mediates registration and message delivery for a single-threaded chat. */
public final class ChatServer {
    private final Map<String, User> users = new LinkedHashMap<>();
    // Blocking is directional and remains in place when a user leaves and rejoins.
    private final Map<String, Set<String>> blockedSenders = new LinkedHashMap<>();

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

    /** Stops future messages from senderName from reaching this recipient. */
    public void blockUser(User recipient, String senderName) {
        requireRegistered(recipient);
        Objects.requireNonNull(senderName, "Sender name must not be null.");
        if (!users.containsKey(senderName)) {
            throw new IllegalArgumentException("Sender is not registered: " + senderName);
        }
        if (recipient.getName().equals(senderName)) {
            throw new IllegalArgumentException("A user cannot block themselves.");
        }
        blockedSenders.computeIfAbsent(recipient.getName(), name -> new LinkedHashSet<>())
                .add(senderName);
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

        // Keep the outgoing message even if every recipient has blocked its sender.
        sender.recordSentMessage(message);
        for (String recipient : message.getRecipients()) {
            User receiver = users.get(recipient);
            // A message addressed to its sender already appears in their history.
            if (receiver != sender && !blockedSenders.getOrDefault(recipient, Collections.emptySet())
                    .contains(sender.getName())) {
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
