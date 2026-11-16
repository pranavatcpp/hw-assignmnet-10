package chat;

import java.util.Arrays;
import java.util.Collections;

/** Dependency-free checks; failures throw AssertionError without needing -ea. */
public final class ChatServerTest {
    public static void main(String[] args) {
        deliversMessagesThroughServer();
        avoidsDuplicateHistoryEntries();
        validatesDeliveryBeforeUpdatingHistory();
        enforcesRegistration();
        System.out.println("All mediator checks passed.");
    }

    private static void deliversMessagesThroughServer() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        User charlie = register(server, "Charlie");

        alice.sendMessage("Bob", "Private message");
        Message direct = alice.getChatHistory().getLastSentMessage();
        check(size(alice) == 1 && size(bob) == 1 && size(charlie) == 0,
                "Direct delivery should reach only its recipient and sender histories.");
        check(bob.getChatHistory().getMessages().get(0) == direct,
                "Sender and recipient should record the same message.");
        check(direct.getSender().equals("Alice") && direct.getRecipients().equals(Arrays.asList("Bob"))
                && direct.getContent().equals("Private message") && direct.getTimestamp() != null,
                "The server should preserve message metadata.");

        bob.sendMessage("Alice", "Reply");
        check(alice.getChatHistory().getLastSentMessage() == direct,
                "A received reply must not replace the last sent message.");

        alice.sendMessage(Arrays.asList("Bob", "Charlie"), "Group message");
        Message group = alice.getChatHistory().getLastSentMessage();
        check(size(alice) == 3 && size(bob) == 3 && size(charlie) == 1,
                "Group messages should appear once in each participant's history.");
        check(bob.getChatHistory().getMessages().get(2) == group
                && charlie.getChatHistory().getMessages().get(0) == group,
                "Every group recipient should receive the same message.");
        check(charlie.getChatHistory().getLastSentMessage() == null,
                "A recipient who has never sent anything should have no last sent message.");
    }

    private static void avoidsDuplicateHistoryEntries() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        alice.sendMessage(Arrays.asList("Bob", "Bob", "Alice"), "One copy each");
        check(size(alice) == 1 && size(bob) == 1,
                "Duplicate recipients and self-delivery must not duplicate history entries.");
        check(alice.getChatHistory().getLastSentMessage().getRecipients().equals(Arrays.asList("Bob", "Alice")),
                "Recipients should be unique and retain their original order.");
    }

    private static void validatesDeliveryBeforeUpdatingHistory() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        expect(IllegalArgumentException.class,
                () -> alice.sendMessage(Arrays.asList("Bob", "Missing"), "Invalid group"));
        expect(IllegalArgumentException.class,
                () -> alice.sendMessage(Collections.emptyList(), "No recipients"));
        expect(IllegalArgumentException.class,
                () -> alice.sendMessage(Arrays.asList("Bob", " "), "Blank recipient"));
        expect(NullPointerException.class, () -> alice.sendMessage("Bob", null));
        check(size(alice) == 0 && size(bob) == 0,
                "Invalid delivery must not update either sender or recipient history.");
    }

    private static void enforcesRegistration() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        User duplicate = new User("Alice", server);
        expect(IllegalArgumentException.class, () -> server.registerUser(duplicate));
        expect(IllegalStateException.class, () -> duplicate.sendMessage("Bob", "Impersonation"));
        expect(IllegalStateException.class, () -> server.unregisterUser(duplicate));

        ChatServer anotherServer = new ChatServer();
        expect(IllegalArgumentException.class, () -> anotherServer.registerUser(alice));
        expect(IllegalStateException.class,
                () -> anotherServer.sendMessage(alice, Arrays.asList("Bob"), "Wrong server"));

        alice.sendMessage("Bob", "Before leaving");
        server.unregisterUser(bob);
        expect(IllegalStateException.class, () -> bob.sendMessage("Alice", "After leaving"));
        expect(IllegalArgumentException.class, () -> alice.sendMessage("Bob", "Unavailable"));
        check(size(alice) == 1 && size(bob) == 1,
                "Unregistering must preserve history and reject subsequent delivery.");

        server.registerUser(bob);
        bob.sendMessage("Alice", "Back again");
        check(size(alice) == 2 && size(bob) == 2,
                "Re-registering should restore delivery without losing history.");
    }

    private static User register(ChatServer server, String name) {
        User user = new User(name, server);
        server.registerUser(user);
        return user;
    }

    private static int size(User user) {
        return user.getChatHistory().getMessages().size();
    }

    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }

    private static void expect(Class<? extends RuntimeException> expected, Runnable operation) {
        try {
            operation.run();
        } catch (RuntimeException exception) {
            if (expected.isInstance(exception)) {
                return;
            }
            throw new AssertionError("Unexpected exception type.", exception);
        }
        throw new AssertionError("Expected " + expected.getSimpleName());
    }
}
