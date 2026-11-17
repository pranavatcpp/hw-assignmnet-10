package chat;

import java.util.Arrays;
import java.util.Iterator;

/** Demonstrates Mediator, Memento, and Iterator with three users and their histories. */
public final class ChatDriver {
    private ChatDriver() {
    }

    public static void main(String[] args) {
        ChatServer server = new ChatServer();
        User alice = new User("Alice", server);
        User bob = new User("Bob", server);
        User charlie = new User("Charlie", server);
        server.registerUser(alice);
        server.registerUser(bob);
        server.registerUser(charlie);

        System.out.println("1. Direct and group messages through the chat server");
        alice.sendMessage("Bob", "Hi Bob!");
        bob.sendMessage("Alice", "Hi Alice!");
        alice.sendMessage(Arrays.asList("Bob", "Charlie"), "Hello, everyone!");
        printHistory(alice);
        printHistory(bob);
        printHistory(charlie);

        System.out.println("2. Bob blocks Alice");
        bob.blockUser("Alice");
        System.out.println("Alice sends another group message. Bob blocks it; Charlie receives it.");
        alice.sendMessage(Arrays.asList("Bob", "Charlie"), "Are you available to study?");
        printHistory(bob);
        printHistory(charlie);

        System.out.println("3. Undo the last sent message using saved snapshots");
        System.out.println("Charlie has only received messages so far.");
        printUndoResult(charlie);
        charlie.sendMessage("Alice", "I can study at 6.");
        System.out.println("Before Alice's undo, her newest history entry is Charlie's reply.");
        printHistory(alice);
        printLastSentMessage(alice);

        printUndoResult(alice);
        System.out.println("Alice's earlier sent message is restored with its original timestamp.");
        System.out.println("Charlie's reply stays in Alice's history.");
        printHistory(alice);
        printLastSentMessage(alice);
        System.out.println("Undo changes Alice's local history; Charlie keeps the delivered message.");
        printHistory(charlie);

        System.out.println("4. Iterate through history by user");
        printMessagesByUser(alice, bob);
        printMessagesByUser(alice, charlie);

        System.out.println("5. Unregister a user");
        server.unregisterUser(charlie);
        System.out.println("Charlie has left the chat.");
        try {
            alice.sendMessage("Charlie", "Are you still online?");
        } catch (IllegalArgumentException exception) {
            System.out.println("Message rejected: " + exception.getMessage());
        }
    }

    private static void printUndoResult(User user) {
        if (user.undoLastMessage()) {
            System.out.println(user.getName() + " undid their last sent message.");
        } else {
            System.out.println(user.getName() + " has no sent message to undo.");
        }
        System.out.println();
    }

    private static void printLastSentMessage(User user) {
        Message lastSent = user.getChatHistory().getLastSentMessage();
        System.out.println(user.getName() + "'s last sent message: "
                + (lastSent == null ? "none" : lastSent));
        System.out.println();
    }

    private static void printHistory(User user) {
        System.out.println(user.getName() + "'s history:");
        for (Message entry : user.getChatHistory().getMessages()) {
            System.out.println(entry);
        }
        System.out.println();
    }

    private static void printMessagesByUser(User owner, User userToSearchWith) {
        System.out.println(owner.getName() + "'s history involving " + userToSearchWith.getName() + ":");
        Iterator<Message> messages = owner.iterator(userToSearchWith);
        if (!messages.hasNext()) {
            System.out.println("No matching messages.");
        }
        while (messages.hasNext()) {
            System.out.println(messages.next());
        }
        System.out.println();
    }
}
