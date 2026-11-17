package chat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Dependency-free checks; failures throw AssertionError without needing -ea. */
public final class ChatServerTest {
    public static void main(String[] args) {
        deliversMessagesThroughServer();
        avoidsDuplicateHistoryEntries();
        validatesDeliveryBeforeUpdatingHistory();
        enforcesRegistration();
        blocksOnlyTheSelectedSender();
        deliversGroupsToUnblockedRecipients();
        validatesBlockingRequests();
        preservesBlocksWhenUsersRejoin();
        protectsDeliveredMessageAndHistoryLists();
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

    private static void blocksOnlyTheSelectedSender() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        User charlie = register(server, "Charlie");
        alice.sendMessage("Bob", "Before blocking");
        bob.blockUser("Alice");
        bob.blockUser("Alice");
        alice.sendMessage("Bob", "After blocking");
        check(size(alice) == 2 && size(bob) == 1,
                "Blocking should stop future receipt, preserve earlier history, and record outgoing messages.");
        check(bob.getChatHistory().getMessages().get(0).getContent().equals("Before blocking"),
                "Blocking must not change previously received messages.");

        bob.sendMessage("Alice", "The reverse direction still works");
        charlie.sendMessage("Bob", "Another sender");
        check(size(alice) == 3 && size(bob) == 3 && size(charlie) == 1,
                "Blocking must affect only the selected sender-to-recipient direction.");
    }

    private static void deliversGroupsToUnblockedRecipients() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        User charlie = register(server, "Charlie");
        bob.blockUser("Alice");
        alice.sendMessage(Arrays.asList("Bob", "Charlie", "Bob"), "Group message");
        check(size(alice) == 1 && size(bob) == 0 && size(charlie) == 1,
                "A blocked group recipient must not stop delivery to other recipients.");
        check(charlie.getChatHistory().getMessages().get(0) == alice.getChatHistory().getLastSentMessage(),
                "Unblocked recipients should receive the original message.");

        charlie.blockUser("Alice");
        alice.sendMessage(Arrays.asList("Bob", "Charlie"), "Both recipients blocked me");
        check(size(alice) == 2 && size(bob) == 0 && size(charlie) == 1,
                "When every recipient blocks the sender, only the sender history should change.");
    }

    private static void validatesBlockingRequests() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        User impostor = new User("Bob", server);
        expect(IllegalStateException.class, () -> impostor.blockUser("Alice"));
        expect(IllegalArgumentException.class, () -> bob.blockUser("Missing"));
        expect(IllegalArgumentException.class, () -> bob.blockUser("Bob"));
        expect(NullPointerException.class, () -> bob.blockUser(null));
        alice.sendMessage("Bob", "Invalid requests did not block me");
        check(size(bob) == 1, "Rejected blocking requests must not affect delivery.");
        server.unregisterUser(bob);
        expect(IllegalStateException.class, () -> bob.blockUser("Alice"));
    }

    private static void preservesBlocksWhenUsersRejoin() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        bob.blockUser("Alice");
        server.unregisterUser(alice);
        server.unregisterUser(bob);
        server.registerUser(alice);
        server.registerUser(bob);
        alice.sendMessage("Bob", "After rejoining");
        check(size(alice) == 1 && size(bob) == 0,
                "Leaving and rejoining must not reset blocking preferences.");
    }

    private static void protectsDeliveredMessageAndHistoryLists() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        User charlie = register(server, "Charlie");
        List<String> recipients = new ArrayList<>(Arrays.asList("Bob", "Charlie"));
        alice.sendMessage(recipients, "Original group");
        Message sent = alice.getChatHistory().getLastSentMessage();
        List<Message> earlierHistory = alice.getChatHistory().getMessages();

        recipients.clear();
        recipients.add("Missing");
        check(sent.getRecipients().equals(Arrays.asList("Bob", "Charlie")),
                "Changing the caller's list after sending must not change delivered recipients.");
        expect(UnsupportedOperationException.class, () -> sent.getRecipients().clear());
        expect(UnsupportedOperationException.class, () -> earlierHistory.clear());
        bob.sendMessage("Alice", "Reply");
        check(earlierHistory.size() == 1 && size(alice) == 2 && size(bob) == 2 && size(charlie) == 1,
                "A returned history copy must not change when later messages arrive.");
        check(alice.undoLastMessage() && size(alice) == 1,
                "Undo should preserve the reply even after callers inspect earlier history copies.");
        check(earlierHistory.get(0) == sent && bob.getChatHistory().getMessages().get(0) == sent,
                "Local undo must not modify previously returned or delivered message data.");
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
