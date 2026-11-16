package chat;

import java.util.Arrays;

/** Demonstrates message delivery and recipient-specific blocking through the mediator. */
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

        alice.sendMessage("Bob", "Hi Bob!");
        bob.sendMessage("Alice", "Hi Alice!");
        alice.sendMessage(Arrays.asList("Bob", "Charlie"), "Hello, everyone!");

        bob.blockUser("Alice");
        System.out.println("Bob blocked Alice. Her next group message reaches only Charlie.");
        alice.sendMessage(Arrays.asList("Bob", "Charlie"), "Are you available to study?");

        printHistory(alice);
        printHistory(bob);
        printHistory(charlie);

        server.unregisterUser(charlie);
        System.out.println("Charlie has left the chat.");
    }

    private static void printHistory(User user) {
        System.out.println(user.getName() + "'s history:");
        for (Message entry : user.getChatHistory().getMessages()) {
            System.out.println(entry);
        }
        System.out.println();
    }
}
