package chat;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** A chat participant whose outgoing messages always go through the server. */
public final class User {
    private final String name;
    private final ChatServer server;
    private final ChatHistory chatHistory;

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

    public void sendMessage(String recipient, String content) {
        sendMessage(Collections.singletonList(recipient), content);
    }

    public void sendMessage(List<String> recipients, String content) {
        server.sendMessage(this, recipients, content);
    }

    public void blockUser(String senderName) {
        server.blockUser(this, senderName);
    }

    ChatServer getServer() {
        return server;
    }

    // Called by ChatServer after it has validated the complete delivery.
    void recordSentMessage(Message message) {
        chatHistory.addMessage(message);
    }

    void receiveMessage(Message message) {
        chatHistory.addMessage(message);
    }
}
