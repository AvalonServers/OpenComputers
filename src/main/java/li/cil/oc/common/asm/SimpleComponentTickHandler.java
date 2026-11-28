package li.cil.oc.common.asm;

import li.cil.oc.api.Network;
import li.cil.oc.util.SideTracker;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;

// This class is used for adding simple components to the component network.
// It is triggered from a validate call, and executed in the next update tick.
public final class SimpleComponentTickHandler {
    private static final Logger log = LogManager.getLogger("OpenComputers");

    public static final ArrayList<Runnable> pending = new java.util.ArrayList<Runnable>();

    public static final SimpleComponentTickHandler Instance = new SimpleComponentTickHandler();

    private SimpleComponentTickHandler() {
    }

    public static void schedule(final TileEntity tileEntity) {
        if (SideTracker.isServer()) {
            synchronized (pending) {
                pending.add(new Runnable() {
                    @Override
                    public void run() {
                        // The chunk can unload before this tick, for one loaded only to look
                        // something up. Joining looks the tile entity up by position, which
                        // would load the chunk all over again, so skip it unless it is still
                        // the tile entity loaded there.
                        final World world = tileEntity.getWorld();
                        if (world != null && !tileEntity.isInvalid() && world.isBlockLoaded(tileEntity.getPos())
                                && world.getTileEntity(tileEntity.getPos()) == tileEntity) {
                            Network.joinOrCreateNetwork(tileEntity);
                        }
                    }
                });
            }
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.START) {
            final Runnable[] adds;
            synchronized (pending) {
                adds = pending.toArray(new Runnable[pending.size()]);
                pending.clear();
            }
            for (Runnable runnable : adds) {
                try {
                    runnable.run();
                } catch (Throwable t) {
                    log.warn("Error in scheduled tick action.", t);
                }
            }
        }
    }
}
