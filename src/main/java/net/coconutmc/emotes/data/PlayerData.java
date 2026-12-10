package net.coconutmc.emotes.data;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Per-player emote state. Mutated on the main thread; persisted asynchronously by {@link Storage}. */
public final class PlayerData {
    public final UUID id;
    public final Set<String> unlocked = ConcurrentHashMap.newKeySet();
    /** Eight wheel slots, null = empty. */
    public final String[] equipped = new String[8];
    public volatile boolean effects = true;
    public volatile boolean sounds = true;
    public volatile boolean dirty;
    /** false for placeholders (still loading / load failed): never written back to disk. */
    public volatile boolean loaded = true;
    public volatile boolean brandNew;
    public volatile long cooldownUntil;

    public PlayerData(UUID id) { this.id = id; }
}
