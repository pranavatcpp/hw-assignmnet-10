package chat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/** Checks filtered traversal and the Iterator contract without external libraries. */
public final class MessageIteratorTest {
    public static void main(String[] args) {
        matchesSenderAndRecipientsByName();
        handlesEmptyAndUnmatchedHistories();
        followsIteratorContract();
        delegatesFromUserAfterBlockingAndUndo();
        preservesSeparateMessagesWithIdenticalFields();
        System.out.println("All iterator checks passed.");
    }

    private static void matchesSenderAndRecipientsByName() {
        ChatHistory history = new ChatHistory("Alice");
        Message unrelated = message("Alice", "Unrelated", "Charlie");
        Message sentByBob = message("Bob", "From Bob", "Alice");
        Message groupToBob = message("Alice", "Group to Bob", "Charlie", "Bob");
        Message both = message("Bob", "Bob appears in both fields", "Alice", "Bob");
        history.addMessage(unrelated);
        history.addMessage(sentByBob);
        history.addMessage(unrelated);
        history.addMessage(groupToBob);
        history.addMessage(both);
        history.addMessage(unrelated);

        // A separate User with the same name must work; matching is not by identity.
        User searchUser = new User("Bob", new ChatServer());
        IterableByUser iterable = history;
        check(collect(iterable.iterator(searchUser)).equals(Arrays.asList(sentByBob, groupToBob, both)),
                "Search must match either sender or recipients, once per entry, in history order.");
        check(!history.iterator(new User("bob", new ChatServer())).hasNext(),
                "User name matching should be case-sensitive, like server registration.");
        expect(NullPointerException.class, () -> history.iterator(null));
    }

    private static void handlesEmptyAndUnmatchedHistories() {
        ChatHistory history = new ChatHistory("Alice");
        User bob = new User("Bob", new ChatServer());
        Iterator<Message> empty = history.iterator(bob);
        check(!empty.hasNext(), "Empty histories must have no next element.");
        expect(NoSuchElementException.class, () -> empty.next());
        history.addMessage(message("Charlie", "No match", "Alice"));
        Iterator<Message> unmatched = history.iterator(bob);
        check(!unmatched.hasNext() && !unmatched.hasNext(), "No-match searches must stay exhausted.");
        expect(NoSuchElementException.class, () -> unmatched.next());
    }

    private static void followsIteratorContract() {
        ChatHistory history = new ChatHistory("Alice");
        User bob = new User("Bob", new ChatServer());
        Message first = message("Alice", "First", "Bob");
        Message second = message("Bob", "Second", "Alice");
        history.addMessage(message("Alice", "Skip", "Charlie"));
        history.addMessage(first);
        history.addMessage(message("Charlie", "Skip again", "Alice"));
        history.addMessage(second);
        Iterator<Message> iterator = history.iterator(bob);
        Iterator<Message> independent = history.iterator(bob);
        check(iterator.hasNext() && iterator.hasNext() && iterator.next() == first,
                "Repeated hasNext calls must not consume a matching message.");
        check(iterator.next() == second, "next must find matches without a preceding hasNext call.");
        check(!iterator.hasNext(), "Iterator should finish after the last match.");
        expect(NoSuchElementException.class, () -> iterator.next());
        check(independent.next() == first, "Separate iterators must keep independent positions.");
        expect(UnsupportedOperationException.class, () -> independent.remove());
        check(history.getMessages().size() == 4, "Iteration must not change chat history.");
    }

    private static void delegatesFromUserAfterBlockingAndUndo() {
        ChatServer server = new ChatServer();
        User alice = register(server, "Alice");
        User bob = register(server, "Bob");
        User charlie = register(server, "Charlie");
        alice.sendMessage("Bob", "First");
        bob.blockUser("Alice");
        alice.sendMessage(Arrays.asList("Bob", "Charlie"), "Group");
        charlie.sendMessage("Alice", "Reply");
        alice.undoLastMessage();

        IterableByUser iterable = alice;
        List<Message> matches = collect(iterable.iterator(bob));
        check(matches.size() == 1 && matches.get(0).getContent().equals("First"),
                "User iteration must delegate to the restored history and omit undone messages.");
        check(collect(bob.iterator(alice)).size() == 1,
                "Blocked messages must not appear in the recipient's filtered history.");
        List<Message> delivered = collect(charlie.iterator(alice));
        check(delivered.size() == 2 && delivered.get(0).getContent().equals("Group")
                && delivered.get(1).getContent().equals("Reply"),
                "Recipient iteration must include retained delivery and messages sent back to the searched user.");
    }

    private static void preservesSeparateMessagesWithIdenticalFields() {
        ChatHistory history = new ChatHistory("Alice");
        User bob = new User("Bob", new ChatServer());
        Message first = message("Alice", "Repeated text", "Bob");
        Message second = message("Alice", "Repeated text", "Bob");
        history.addMessage(first);
        history.addMessage(second);
        check(collect(history.iterator(bob)).equals(Arrays.asList(first, second)),
                "Filtering must return both entries even when sender, recipients, timestamp, and text match.");
    }

    private static Message message(String sender, String content, String... recipients) {
        return new Message(sender, Arrays.asList(recipients), Instant.parse("2026-11-16T12:00:00Z"), content);
    }

    private static User register(ChatServer server, String name) {
        User user = new User(name, server);
        server.registerUser(user);
        return user;
    }

    private static List<Message> collect(Iterator<Message> iterator) {
        List<Message> messages = new ArrayList<>();
        while (iterator.hasNext()) {
            messages.add(iterator.next());
        }
        return messages;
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

    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
