package com.circulation.applied_tic.part;

import java.util.Collection;
import java.util.Collections;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import tconstruct.library.TConstructRegistry;
import tconstruct.library.tools.CustomMaterial;

public class MEPartMaterial extends CustomMaterial {

    private static final Int2ObjectMap<MEPartMaterial> MATERIALS = new Int2ObjectLinkedOpenHashMap<>();

    // The AE2 label identifies the input component. Only its multiplier affects the assembled cell.
    private final int kilobytes;
    private final int multiplier;

    private MEPartMaterial(int id, int kilobytes, int multiplier, int color, ItemStack input, Item part) {
        super(id, 2, input, new ItemStack(part, 1, id), color);
        this.kilobytes = kilobytes;
        this.multiplier = multiplier;
    }

    public static MEPartMaterial register(int id, int kilobytes, int multiplier, int color, ItemStack input,
        Item part) {
        if (id < 0 || id >= Short.MAX_VALUE || kilobytes <= 0 || multiplier <= 0 || MATERIALS.containsKey(id)) {
            throw new IllegalArgumentException("Invalid or duplicate storage component " + id);
        }
        var material = new MEPartMaterial(id, kilobytes, multiplier, color, input, part);
        MATERIALS.put(id, material);
        TConstructRegistry.addCustomMaterial(material);
        return material;
    }

    public static Collection<MEPartMaterial> all() {
        return Collections.unmodifiableCollection(MATERIALS.values());
    }

    public static MEPartMaterial getMaterial(int id) {
        return MATERIALS.get(id);
    }

    public int kilobytes() {
        return kilobytes;
    }

    public int multiplier() {
        return multiplier;
    }
}
