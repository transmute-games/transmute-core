package TransmuteCore.world;

import TransmuteCore.assets.AssetManager;
import TransmuteCore.util.verify.AudioProbe;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;

public class TriggerTest
{
    @Test
    public void firesOnceOnEnter()
    {
        World world = World.grid(8, 8, 16);
        AtomicInteger enters = new AtomicInteger();
        world.addTrigger(new Trigger(32, 32, 16, 16, a -> enters.incrementAndGet()));

        World.Actor actor = World.Actor.colored(16, 32, 16, 16, 0xFFFFFFFF);
        world.add(actor);
        world.update(null, 1);
        assertEquals(0, enters.get());

        actor.tryMove(16, 0);
        world.update(null, 1);
        assertEquals(1, enters.get());

        world.update(null, 1);
        assertEquals(1, enters.get()); // still inside — no re-fire
    }

    /** Stated intent: the RPG starter keeps running when the player reaches the coin. */
    @Test
    public void aSoundTheGameNeverLoadedDoesNotStopIt()
    {
        // The starter's manifest names a "pickup" sound for its coin but ships no sound file.
        AssetManager.setGlobalInstance(new AssetManager());
        World world = World.grid(40, 20, 16);
        world.addTrigger(Trigger.named("coin", 96, 32, 16, 16, "pickup"));
        world.add(World.Actor.colored(96, 32, 16, 16, 0xFF6496FF));

        try (AudioProbe probe = AudioProbe.install())
        {
            world.update(null, 1);
            probe.assertPlayed("pickup");
        }
    }
}
