package chat;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/** Checks snapshot restoration and undo behavior without external test libraries. */
public final class MessageUndoTest {
    public static void main(String[] args) {
        restoresMessageStateFromMemento();
        handlesEmptyAndReceivedOnlyHistory();
        restoresPreviousSendAndPreservesIncomingMessages();
        preservesRecipientHistories();
        ignoresFailedSendsAndSupportsNewSendsAfterUndo();
        undoesBlockedAndSelfAddressedMessages();
        handlesInterleavedUndosAndNewSends();
        distinguishesSendsWithIdenticalContent();
        System.out.println("All memento and undo checks passed.");
    }

    private static void restoresMessageStateFromMemento() {
        Instant timestamp = Instant.parse("2026-11-16T12:00:00Z");
        Message original = new Message("Alice", Arrays.asList("Bob", "Charlie"), timestamp, "Saved content");
        MessageMemento snapshot = original.createMemento();
        Message restored = Message.fromMemento(snapshot);
        check(restored != original, "Restoration should create an independent message.");
        check(restored.getSender().equals("Alice")
                && restored.getRecipients().equals(Arrays.asList("Bob", "Charlie"))
                && restored.getTimestamp().equals(timestamp)
                && restored.getContent().equals("Saved content"),
                "Memento restoration must preserve all original message fields.");
        try {
            snapshot.getRecipients().clear();
            throw new AssertionError("Saved recipients must be immutable.");
        } catch (UnsupportedOperationException expected) {
            // The memento cannot be changed by its caretaker.
        }
    }

    private static void handlesEmptyAndReceivedOnlyHistory() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        check(!alice.undoLastMessage(), "Undo on empty history should return false.");
        bob.sendMessage("Alice", "Incoming only");
        check(!alice.undoLastMessage(), "Receiving a message must not create an undo checkpoint.");
        check(contents(alice).equals(Arrays.asList("Incoming only")),
                "Undo must not remove messages received from another user.");
    }

    private static void restoresPreviousSendAndPreservesIncomingMessages() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        bob.sendMessage("Alice", "Before first send");
        alice.sendMessage("Bob", "First");
        Message first = alice.getChatHistory().getLastSentMessage();
        bob.sendMessage("Alice", "Between sends");
        alice.sendMessage("Bob", "Second");
        bob.sendMessage("Alice", "After second send");

        check(alice.undoLastMessage(), "The second send should be undoable.");
        Message restored = alice.getChatHistory().getLastSentMessage();
        check(restored != first && restored.getContent().equals(first.getContent())
                && restored.getTimestamp().equals(first.getTimestamp()),
                "Undo must reconstruct the earlier sent message from its saved state.");
        check(contents(alice).equals(Arrays.asList("Before first send", "First", "Between sends", "After second send")),
                "Undo must preserve incoming messages on both sides of the checkpoint in order.");

        check(alice.undoLastMessage(), "The first send should still be undoable.");
        check(alice.getChatHistory().getLastSentMessage() == null,
                "Undoing every send should leave no last sent message.");
        check(contents(alice).equals(Arrays.asList("Before first send", "Between sends", "After second send")),
                "Repeated undo must retain every received message exactly once.");
        check(!alice.undoLastMessage(), "Exhausted undo history should return false.");
    }

    private static void preservesRecipientHistories() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        User charlie = register(server, "Charlie");
        alice.sendMessage(Arrays.asList("Bob", "Charlie"), "Delivered group message");
        Message delivered = alice.getChatHistory().getLastSentMessage();
        check(alice.undoLastMessage(), "Group messages should be undoable locally.");
        check(contents(alice).isEmpty(), "Undoing a first send should restore an empty sender history.");
        check(bob.getChatHistory().getMessages().get(0) == delivered
                && charlie.getChatHistory().getMessages().get(0) == delivered
                && delivered.getContent().equals("Delivered group message"),
                "Local undo must not remove or modify messages already delivered to recipients.");
    }

    private static void ignoresFailedSendsAndSupportsNewSendsAfterUndo() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        alice.sendMessage("Bob", "First");
        try {
            alice.sendMessage(Arrays.asList("Bob", "Missing"), "Rejected");
            throw new AssertionError("Unknown recipients should reject delivery.");
        } catch (IllegalArgumentException expected) {
            // An unsuccessful send must not replace the previous undo checkpoint.
        }
        check(alice.undoLastMessage() && contents(alice).isEmpty() && !alice.undoLastMessage(),
                "A failed send must not create an extra undo step.");

        bob.sendMessage("Alice", "Still here");
        alice.sendMessage("Bob", "New send after undo");
        check(alice.undoLastMessage() && contents(alice).equals(Arrays.asList("Still here")),
                "A new send after undo should capture the restored history, including later receipts.");
        check(!alice.undoLastMessage(), "An undone send must not reappear in the undo stack.");
    }

    private static void undoesBlockedAndSelfAddressedMessages() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        bob.blockUser("Alice");
        alice.sendMessage("Bob", "Blocked");
        check(alice.undoLastMessage() && contents(alice).isEmpty() && contents(bob).isEmpty(),
                "A send with no unblocked recipients should still be undoable locally.");
        alice.sendMessage("Alice", "Note to myself");
        check(alice.undoLastMessage() && contents(alice).isEmpty(),
                "A self-addressed message should be removed once during undo.");
        alice.sendMessage("Bob", "Still blocked");
        check(contents(bob).isEmpty(), "Undo must not change server blocking rules.");
    }

    private static void handlesInterleavedUndosAndNewSends() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        User charlie = register(server, "Charlie");
        alice.sendMessage("Bob", "First send");
        bob.sendMessage("Alice", "First reply");
        alice.sendMessage("Bob", "Second send");
        charlie.sendMessage("Alice", "Charlie's first reply");
        check(alice.undoLastMessage() && bob.undoLastMessage(),
                "Each user should be able to undo their own most recent send independently.");
        check(contents(alice).equals(Arrays.asList("First send", "First reply", "Charlie's first reply")),
                "Another user's undo must not retract a reply already received.");

        bob.sendMessage("Alice", "New reply");
        alice.sendMessage("Bob", "Replacement send");
        charlie.sendMessage("Alice", "Charlie's second reply");
        check(alice.undoLastMessage() && alice.undoLastMessage(),
                "Undo should handle a new send after an earlier undo, then reach older checkpoints.");
        check(contents(alice).equals(Arrays.asList(
                "First reply", "Charlie's first reply", "New reply", "Charlie's second reply")),
                "Interleaved undo must preserve all received messages once and in order.");
        check(alice.getChatHistory().getLastSentMessage() == null && !alice.undoLastMessage(),
                "Undo checkpoints should be exhausted after every remaining send is undone.");
        check(contents(bob).equals(Arrays.asList("First send", "Second send", "New reply", "Replacement send")),
                "The recipient must retain delivered sends even when the sender undoes them.");
    }

    private static void distinguishesSendsWithIdenticalContent() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        User charlie = register(server, "Charlie");
        alice.sendMessage("Bob", "Same text");
        Message first = alice.getChatHistory().getLastSentMessage();
        alice.sendMessage("Charlie", "Same text");

        check(alice.undoLastMessage(), "Identical text must not merge separate undo steps.");
        Message restored = alice.getChatHistory().getLastSentMessage();
        check(restored.getRecipients().equals(Arrays.asList("Bob"))
                && restored.getTimestamp().equals(first.getTimestamp())
                && contents(alice).equals(Arrays.asList("Same text")),
                "Undo must restore the correct earlier send, including its recipients and timestamp.");
        check(alice.undoLastMessage() && contents(alice).isEmpty() && !alice.undoLastMessage(),
                "Both identical-content sends should be undoable exactly once.");
        check(contents(bob).equals(Arrays.asList("Same text"))
                && contents(charlie).equals(Arrays.asList("Same text")),
                "Undo must preserve both independently delivered copies.");
    }

    private static User register(ChatServer server, String name) {
        User user = new User(name, server);
        server.registerUser(user);
        return user;
    }

    private static List<String> contents(User user) {
        List<String> contents = new java.util.ArrayList<>();
        for (Message message : user.getChatHistory().getMessages()) {
            contents.add(message.getContent());
        }
        return contents;
    }

    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
