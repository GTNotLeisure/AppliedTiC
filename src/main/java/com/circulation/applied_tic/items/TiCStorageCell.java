package com.circulation.applied_tic.items;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.circulation.applied_tic.client.CellDisplay;
import com.circulation.applied_tic.handler.StorageHandler;
import com.circulation.applied_tic.part.MEPartMaterial;
import com.circulation.applied_tic.registry.ItemRegistry;
import com.circulation.applied_tic.storage.CellStats;
import com.gtnewhorizon.gtnhlib.item.ItemStackNBT;

import appeng.api.config.FuzzyMode;
import appeng.api.implementations.items.IStorageCell;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.helpers.ICellRestriction;
import appeng.items.contents.CellConfig;
import appeng.items.contents.CellUpgrades;
import appeng.tile.inventory.IAEStackInventory;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import tconstruct.library.crafting.ToolBuilder;
import tconstruct.library.tools.ToolCore;
import tconstruct.tools.TinkerTools;

public class TiCStorageCell extends ToolCore implements IStorageCell, ICellRestriction {

    private static final String TYPE_LIMIT = "cellRestrictionTypes";
    private static final String ITEM_LIMIT = "cellRestrictionAmount";
    private static final CellRestrictionData NO_LIMITS = new CellRestrictionData((byte) 0, 0);

    public TiCStorageCell() {
        super(0);
        setMaxDamage(0);
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return 0;
    }

    @Override
    public int getDamage(ItemStack stack) {
        return 0;
    }

    @Override
    public void setDamage(ItemStack stack, int damage) {
        // Storage cells have no tool wear or energy-based damage bar.
    }

    @Override
    public float getDamageModifier() {
        return 0;
    }

    @Override
    public String getModifyType() {
        return "AppliedTiCCell";
    }

    @Override
    public String[] getTraits() {
        return new String[] { "cell" };
    }

    @Override
    public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean held) {
        if (!world.isRemote && entity instanceof EntityPlayer) StorageHandler.INSTANCE.refresh(stack);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        return stack;
    }

    @Override
    public boolean onBlockStartBreak(ItemStack stack, int x, int y, int z, EntityPlayer player) {
        return true;
    }

    @Override
    public boolean onBlockDestroyed(ItemStack stack, World world, Block block, int x, int y, int z,
        EntityLivingBase player) {
        return false;
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, EntityPlayer player, Entity entity) {
        return true;
    }

    @Override
    public void getSubItems(Item item, CreativeTabs tab, List<ItemStack> list) {
        for (var material : MEPartMaterial.all()) {
            addExample(TinkerTools.MaterialID.Steel, material, null, list);
        }
    }

    @Override
    public void buildTool(int id, String name, List<ItemStack> list) {
        for (var material : MEPartMaterial.all()) {
            addExample(id, material, name, list);
            return;
        }
    }

    private void addExample(int id, MEPartMaterial component, String name, List<ItemStack> list) {
        var tool = ToolBuilder.instance.buildTool(
            new ItemStack(getHeadItem(), 1, id),
            new ItemStack(getHandleItem(), 1, id),
            component.craftingItem.copy(),
            name);
        if (tool != null) {
            CellStats.toolTag(tool)
                .setBoolean("Built", true);
            list.add(tool);
        }
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        var material = CellStats.component(stack);
        return material == null ? getLocalizedToolName()
            : StatCollector.translateToLocalFormatted("applied_tic.cell.name", material.kilobytes());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> lines, boolean advanced) {
        CellDisplay.addTooltip(stack, lines, advanced);
    }

    @Override
    public String getIconSuffix(int partType) {
        return switch (partType) {
            case 0 -> "_me_cell_housing";
            case 1 -> "_me_cell_housing_broken";
            case 2 -> "_me_cell_core";
            case 3 -> "_me_cell_part";
            default -> "";
        };
    }

    @Override
    protected int getDefaultColor(int renderPass, int materialID) {
        if (renderPass == 2) {
            var material = MEPartMaterial.getMaterial(materialID);
            if (material != null) return material.color;
        }
        return super.getDefaultColor(renderPass, materialID);
    }

    @Override
    public String getEffectSuffix() {
        return "_me_cell_effect";
    }

    @Override
    public String getDefaultFolder() {
        return "me_cell";
    }

    @Override
    public Item getHeadItem() {
        return ItemRegistry.housing;
    }

    @Override
    public Item getHandleItem() {
        return ItemRegistry.core;
    }

    @Override
    public Item getAccessoryItem() {
        return ItemRegistry.part;
    }

    @Override
    public boolean isEditable(ItemStack stack) {
        return isStorageCell(stack);
    }

    @Override
    public IInventory getUpgradesInventory(ItemStack stack) {
        return new CellUpgrades(stack, CellStats.UPGRADE_SLOTS);
    }

    @Override
    public IAEStackInventory getConfigAEInventory(ItemStack stack) {
        return new CellConfig(stack);
    }

    @Override
    public FuzzyMode getFuzzyMode(ItemStack stack) {
        return FuzzyMode.fromItemStack(stack);
    }

    @Override
    public void setFuzzyMode(ItemStack stack, FuzzyMode mode) {
        ItemStackNBT.setString(stack, "FuzzyMode", mode.name());
    }

    @Override
    public String getOreFilter(ItemStack stack) {
        return ItemStackNBT.getString(stack, "OreFilter");
    }

    @Override
    public void setOreFilter(ItemStack stack, String filter) {
        ItemStackNBT.setString(stack, "OreFilter", filter);
    }

    @Override
    @Deprecated
    public int getBytes(ItemStack stack) {
        return (int) Math.min(Integer.MAX_VALUE, getBytesLong(stack));
    }

    @Override
    public long getBytesLong(ItemStack stack) {
        return CellStats.of(stack)
            .bytes();
    }

    @Override
    @Deprecated
    public int BytePerType(ItemStack stack) {
        return getBytesPerType(stack);
    }

    @Override
    public int getBytesPerType(ItemStack stack) {
        return CellStats.of(stack)
            .bytesPerType();
    }

    @Override
    public int getTotalTypes(ItemStack stack) {
        return CellStats.of(stack)
            .types();
    }

    @Override
    public boolean isBlackListed(IAEStack<?> input) {
        return input instanceof IAEItemStack item && item.getItem() instanceof IStorageCell other
            && !other.storableInStorageCell();
    }

    @Override
    public boolean storableInStorageCell() {
        return false;
    }

    @Override
    public boolean isStorageCell(ItemStack stack) {
        return stack != null && stack.getItem() == this
            && stack.hasTagCompound()
            && !stack.getTagCompound()
                .hasKey("uuid")
            && getBytesLong(stack) > 0;
    }

    @Override
    public double getIdleDrain(ItemStack stack) {
        return stack == null ? getIdleDrain()
            : CellStats.of(stack)
                .idleDrain();
    }

    @Override
    public double getIdleDrain() {
        return 0.5;
    }

    @Override
    public CellData getCellData(ItemStack stack) {
        var stats = CellStats.of(stack);
        return new CellData(stats.bytes(), stats.types(), stats.bytesPerType(), stats.itemsPerByte());
    }

    @Override
    public CellRestrictionData getCellRestrictionData(ItemStack stack) {
        return limits(stack, ItemStackNBT.getByte(stack, TYPE_LIMIT), ItemStackNBT.getLong(stack, ITEM_LIMIT));
    }

    private CellRestrictionData limits(ItemStack stack, int types, long amount) {
        if (types <= 0 && amount <= 0) return NO_LIMITS;
        var stats = CellStats.of(stack);
        int limit = Math.clamp(types, 0, stats.types());
        long capacity = stats.capacity(limit == 0 ? stats.types() : limit);
        return new CellRestrictionData((byte) limit, Math.clamp(amount, 0L, capacity));
    }

    @Override
    public void setCellRestriction(ItemStack stack, CellRestrictionData restriction) {
        var bounded = limits(stack, restriction.restrictionTypes, restriction.restrictionAmount);
        if (bounded.isReset()) {
            ItemStackNBT.removeTag(stack, TYPE_LIMIT);
            ItemStackNBT.removeTag(stack, ITEM_LIMIT);
        } else {
            ItemStackNBT.setByte(stack, TYPE_LIMIT, bounded.restrictionTypes);
            ItemStackNBT.setLong(stack, ITEM_LIMIT, bounded.restrictionAmount);
        }
    }
}
