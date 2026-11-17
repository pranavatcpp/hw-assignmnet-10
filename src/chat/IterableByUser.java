package chat;

import java.util.Iterator;

/** Provides message iteration filtered by a user's name. */
public interface IterableByUser {
    Iterator<Message> iterator(User userToSearchWith);
}
