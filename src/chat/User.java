package chat;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/** A chat participant whose outgoing messages always go through the server. */
public final class User implements IterableByUser {
    private final String name;
    private final ChatServer server;
    private final ChatHistory chatHistory;
    // Caretaker: retains checkpoints without interpreting their saved message state.
    private final Deque<List<MessageMemento>> undoHistory = new ArrayDeque<>();

    public User(String name, ChatServer server) {
        this.chatHistory = new ChatHistory(name);
        this.name = name;
        this.server = Objects.requireNonNull(server, "Server must not be null.");
    }

    public String getName() {
        return name;
    }

    public ChatHistory getChatHistory() {
        return chatHistory;
    }

    @Override
    public Iterator<Message> iterator(User userToSearchWith) {
        return chatHistory.iterator(userToSearchWith);
    }

    public void sendMessage(String recipient, String content) {
        sendMessage(Collections.singletonList(recipient), content);
    }

    public void sendMessage(List<String> recipients, String content) {
        server.sendMessage(this, recipients, content);
    }

    public void blockUser(String senderName) {
        server.blockUser(this, senderName);
    }

    /**
     * Undoes the latest successful send in this user's local history. Received
     * messages and recipients' histories are preserved. Returns false if no send remains.
     */
    public boolean undoLastMessage() {
        if (undoHistory.isEmpty()) {
            return false;
        }
        chatHistory.restoreSnapshot(undoHistory.pop());
        return true;
    }

    ChatServer getServer() {
        return server;
    }

    // Called by ChatServer after it has validated the complete delivery.
    void recordSentMessage(Message message) {
        undoHistory.push(chatHistory.createSnapshot());
        chatHistory.addMessage(message);
    }

    void receiveMessage(Message message) {
        chatHistory.addMessage(message);
    }
}
