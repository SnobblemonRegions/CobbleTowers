package com.cobbletowers.battle.cobblemon;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Which logins are over, by entity id: a respawn keeps it, a new login gets a new one. {@link #leave} comes on a network thread and waits for work
 * in progress; work that begins after it is not done. Work may contain work.
 */
final class LeftPlayers {

    private final Set<Integer> left = new HashSet<>();

    synchronized void leave(int login) {
        left.add(login);
    }

    synchronized boolean has(int login) {
        return left.contains(login);
    }

    synchronized <T> T whileHere(int login, T otherwise, Supplier<T> work) {
        return left.contains(login) ? otherwise : work.get();
    }

    synchronized void clear() {
        left.clear();
    }
}
