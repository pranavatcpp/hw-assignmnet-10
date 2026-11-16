package chat;

import java.time.Instant;
import java.util.Arrays;

/** Initial model demonstration; server-mediated communication will be added next. */
public final class ChatDriver {
    private ChatDriver() {
    }

    public static void main(String[] args) {
        ChatHistory history = new ChatHistory("Alice");
        Message message = new Message(
                "Alice", Arrays.asList("Bob", "Charlie"), Instant.now(), "Hello, everyone!");
        history.addMessage(message);

        System.out.println("Chat application: message and history models");
        System.out.println("Alice's history:");
        for (Message entry : history.getMessages()) {
            System.out.println(entry);
        }
        System.out.println("Last sent message: " + history.getLastSentMessage().getContent());
    }
}
