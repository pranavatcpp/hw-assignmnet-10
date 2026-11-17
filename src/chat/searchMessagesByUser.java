package chat;

import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/** Iterates over messages sent or received by a user, in history order. */
// The lowercase class name follows the assignment's requested name.
public final class searchMessagesByUser implements Iterator<Message> {
    private final List<Message> messages;
    private final String userName;
    private int index;

    public searchMessagesByUser(ChatHistory history, User userToSearchWith) {
        this.messages = Objects.requireNonNull(history, "History must not be null.").getMessages();
        this.userName = Objects.requireNonNull(userToSearchWith, "Search user must not be null.").getName();
    }

    @Override
    public boolean hasNext() {
        while (index < messages.size()) {
            Message message = messages.get(index);
            if (userName.equals(message.getSender()) || message.getRecipients().contains(userName)) {
                return true;
            }
            index++;
        }
        return false;
    }

    @Override
    public Message next() {
        if (!hasNext()) {
            throw new NoSuchElementException("No more messages involving " + userName + ".");
        }
        return messages.get(index++);
    }
}
