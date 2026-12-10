package net.coconutmc.emotes.anim;

/** One animation. Called once per server tick while the emote is playing (s.t = 0 .. s.dur-1). */
@FunctionalInterface
public interface Script {
    void tick(EmoteSession s);
}
