package dev.glacierlabs.glaciertabletop.runtime.table;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

final class ClientDisplays {
    private static final String GAME = "net.minecraft.network.protocol.game.";
    private static volatile ClientDisplays active;
    private static boolean searched;

    private final Constructor<?> add;
    private final Constructor<?> data;
    private final Constructor<?> remove;
    private final Constructor<?> bundle;
    private final Method handle;
    private final Method type;
    private final Method values;
    private final Method all;
    private final Method dirty;
    private final Method send;
    private final Field connection;
    private final Object still;

    private ClientDisplays() throws ReflectiveOperationException {
        Class<?> entity = Class.forName("net.minecraft.world.entity.Entity");
        Class<?> entityType = Class.forName("net.minecraft.world.entity.EntityType");
        Class<?> vector = Class.forName("net.minecraft.world.phys.Vec3");
        Class<?> synched = Class.forName("net.minecraft.network.syncher.SynchedEntityData");
        add = Class.forName(GAME + "ClientboundAddEntityPacket").getConstructor(int.class, UUID.class, double.class, double.class,
                double.class, float.class, float.class, entityType, int.class, vector, double.class);
        data = Class.forName(GAME + "ClientboundSetEntityDataPacket").getConstructor(int.class, List.class);
        remove = Class.forName(GAME + "ClientboundRemoveEntitiesPacket").getConstructor(int[].class);
        bundle = Class.forName(GAME + "ClientboundBundlePacket").getConstructor(Iterable.class);
        handle = Class.forName(Bukkit.getServer().getClass().getPackageName() + ".entity.CraftEntity").getMethod("getHandle");
        type = entity.getMethod("getType");
        values = entity.getMethod("getEntityData");
        all = synched.getMethod("getNonDefaultValues");
        dirty = synched.getMethod("packDirty");
        connection = Class.forName("net.minecraft.server.level.ServerPlayer").getField("connection");
        send = connection.getType().getMethod("send", Class.forName("net.minecraft.network.protocol.Packet"));
        still = vector.getConstructor(double.class, double.class, double.class).newInstance(0, 0, 0);
    }

    static synchronized ClientDisplays get() {
        if (!searched) {
            searched = true;
            try {
                active = new ClientDisplays();
            } catch (ReflectiveOperationException | LinkageError different) {
                giveUp(different);
            }
        }
        return active;
    }

    private static synchronized void giveUp(Throwable reason) {
        active = null;
        Logger.getLogger("GlacierTabletop").log(Level.WARNING, "This server version can't send screens straight to one player, "
                + "so they're spawned as entities. Everything works, but many screens in one place cost more.", reason);
    }

    void send(Player viewer, Location at, Collection<Display> added, Collection<Display> changed, List<Integer> removed) {
        if (this != active) {
            return;
        }
        try {
            List<Object> packets = new ArrayList<>();
            for (Display display : added) {
                Object entity = handle.invoke(display);
                packets.add(add.newInstance(display.getEntityId(), display.getUniqueId(), at.getX(), at.getY(), at.getZ(),
                        at.getPitch(), at.getYaw(), type.invoke(entity), 0, still, 0.0));
                Object state = values.invoke(entity);
                data(packets, display, all.invoke(state));
                dirty.invoke(state);
            }
            for (Display display : changed) {
                data(packets, display, dirty.invoke(values.invoke(handle.invoke(display))));
            }
            if (!removed.isEmpty()) {
                packets.add(remove.newInstance((Object) removed.stream().mapToInt(Integer::intValue).toArray()));
            }
            if (!packets.isEmpty()) {
                send.invoke(connection.get(handle.invoke(viewer)), bundle.newInstance(packets));
            }
        } catch (ReflectiveOperationException | LinkageError different) {
            giveUp(different);
        }
    }

    private void data(List<Object> packets, Display display, Object changes) throws ReflectiveOperationException {
        if (changes != null) {
            packets.add(data.newInstance(display.getEntityId(), changes));
        }
    }
}
