package com.circulation.applied_tic.handler;

import static com.circulation.applied_tic.storage.CellContents.ID;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.WorldEvent;

import com.circulation.applied_tic.AppliedTiC;
import com.circulation.applied_tic.items.TiCStorageCell;
import com.circulation.applied_tic.storage.CellContents;
import com.circulation.applied_tic.storage.CellPreview;
import com.google.common.collect.MapMaker;

import appeng.api.storage.data.IAEItemStack;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import tconstruct.library.event.ToolCraftedEvent;

public class StorageHandler {

    public static final StorageHandler INSTANCE = new StorageHandler();

    // Inventories share one snapshot per world and cell. No data waits in memory for the next world save.
    private final Map<String, CellContents> loaded = new MapMaker().weakValues()
        .makeMap();
    private final Map<NBTTagCompound, CellContents> unbound = new MapMaker().weakKeys()
        .makeMap();
    private final Map<NBTTagCompound, Boolean> checked = new MapMaker().weakKeys()
        .makeMap();
    private final ReentrantReadWriteLock lifecycle = new ReentrantReadWriteLock();
    private Path directory;

    private StorageHandler() {}

    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        if (event.world instanceof WorldServer world && world.provider.dimensionId == 0) {
            switchWorld(
                world.getSaveHandler()
                    .getWorldDirectory()
                    .toPath()
                    .resolve(AppliedTiC.MODID)
                    .resolve("tic_cells"));
        }
    }

    @SubscribeEvent
    public void onCrafted(ToolCraftedEvent event) {
        if (event.tool != null && event.tool.getItem() instanceof TiCStorageCell
            && event.player != null
            && !event.player.worldObj.isRemote) {
            identify(event.tool);
        }
    }

    public void refresh(ItemStack stack) {
        var tag = stack.getTagCompound();
        if (tag == null || tag.hasKey("uuid") || checked.containsKey(tag)) return;
        checked.put(tag, Boolean.TRUE);
        if (!tag.hasKey(ID)) {
            identify(stack);
            return;
        }
        var contents = open(tag);
        if (contents != null) contents.sync(tag);
    }

    public synchronized void identify(ItemStack stack) {
        var tag = stack.getTagCompound();
        if (tag != null && !tag.hasKey(ID) && !tag.hasKey("uuid") && !hasSummary(tag)) {
            bind(tag, unbound.remove(tag));
        }
    }

    private void bind(NBTTagCompound tag, CellContents contents) {
        String key = (contents == null ? UUID.randomUUID() : contents.id()).toString();
        if (contents != null) loaded.put(key, contents);
        tag.setString(ID, key);
    }

    private static boolean hasSummary(NBTTagCompound tag) {
        return tag.hasKey("CellTypes") || tag.getLong("ic") != 0
            || tag.getShort("it") != 0
            || tag.hasKey(CellPreview.ENTRIES)
            || tag.hasKey(CellPreview.REVISION);
    }

    public synchronized CellContents open(NBTTagCompound tag) {
        if (directory == null || tag == null || tag.hasKey("uuid")) return null;
        try {
            if (!tag.hasKey(ID)) {
                if (hasSummary(tag)) return null;
                var contents = unbound.get(tag);
                if (contents == null) {
                    contents = new CellContents(directory, UUID.randomUUID());
                    unbound.put(tag, contents);
                }
                return contents;
            }
            String key = tag.getString(ID);
            var contents = loaded.get(key);
            if (contents == null) {
                var id = UUID.fromString(key);
                if (!id.toString()
                    .equals(key)) throw new IOException("Invalid cell identifier");
                contents = new CellContents(directory, id);
                loaded.put(key, contents);
            }
            if (!contents.initialized() && hasSummary(tag)) throw new IOException("Missing file for cell " + key);
            return contents;
        } catch (IOException | RuntimeException e) {
            AppliedTiC.LOG.error("Unable to load storage cell. Its contents will remain untouched.", e);
            return null;
        }
    }

    public boolean active(NBTTagCompound tag, CellContents contents) {
        if (tag == null || contents == null) return false;
        return tag.hasKey(ID) ? loaded.get(tag.getString(ID)) == contents : unbound.get(tag) == contents;
    }

    public boolean change(ItemStack stack, CellContents contents, IAEItemStack item, long delta) {
        // Different cells can commit concurrently. A world switch must also wait for first-time binding.
        var lock = lifecycle.readLock();
        lock.lock();
        try {
            return commit(stack, contents, item, delta);
        } finally {
            lock.unlock();
        }
    }

    private boolean commit(ItemStack stack, CellContents contents, IAEItemStack item, long delta) {
        var tag = stack.getTagCompound();
        if (!active(tag, contents)) return false;
        try {
            contents.change(stack, item, delta);
        } catch (IOException | RuntimeException e) {
            AppliedTiC.LOG.error("Could not commit change to cell {}. Transfer rejected.", contents.id(), e);
            return false;
        }
        if (!tag.hasKey(ID)) {
            synchronized (this) {
                if (unbound.remove(tag, contents)) bind(tag, contents);
            }
        }
        contents.sync(tag);
        return true;
    }

    public void close() {
        switchWorld(null);
    }

    private void switchWorld(Path next) {
        var lock = lifecycle.writeLock();
        lock.lock();
        try {
            synchronized (this) {
                checked.clear();
                loaded.clear();
                unbound.clear();
                directory = next;
            }
        } finally {
            lock.unlock();
        }
    }
}
