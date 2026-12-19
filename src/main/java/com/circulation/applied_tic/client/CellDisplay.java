package com.circulation.applied_tic.client;

import static appeng.util.item.AEItemStackType.ITEM_STACK_TYPE;
import static com.circulation.applied_tic.part.CellModifier.COMPRESSION;
import static com.circulation.applied_tic.part.CellModifier.EFFICIENCY;
import static com.circulation.applied_tic.part.CellModifier.INDEXING;
import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;
import static net.minecraft.util.StatCollector.canTranslate;
import static net.minecraft.util.StatCollector.translateToLocal;
import static net.minecraft.util.StatCollector.translateToLocalFormatted;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;

import com.circulation.applied_tic.part.CellModifier;
import com.circulation.applied_tic.registry.ItemRegistry;
import com.circulation.applied_tic.storage.CellStats;

import appeng.api.AEApi;
import appeng.api.config.IncludeExclude;
import appeng.api.implementations.items.IUpgradeModule;
import appeng.core.localization.GuiText;
import appeng.me.storage.ItemCellInventoryHandler;
import appeng.util.IterationCounter;
import appeng.util.ReadableNumberConverter;
import appeng.util.prioitylist.OreFilteredList;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import tconstruct.library.TConstructRegistry;

@SideOnly(Side.CLIENT)
public class CellDisplay {

    private static final String SHIFT_KEY = key(EnumChatFormatting.YELLOW, "Shift");
    private static final String CTRL_KEY = key(EnumChatFormatting.DARK_AQUA, "Ctrl");

    private CellDisplay() {}

    private static String key(EnumChatFormatting color, String name) {
        return color.toString() + EnumChatFormatting.ITALIC + name + EnumChatFormatting.RESET + EnumChatFormatting.GRAY;
    }

    private static String keyHint(String translation, String fallback, String key) {
        return EnumChatFormatting.GRAY
            + translateToLocalFormatted(canTranslate(translation) ? translation : fallback, key);
    }

    public static void addTooltip(ItemStack stack, List<String> lines, boolean advanced) {
        var stats = CellStats.of(stack);
        boolean legacy = stack.hasTagCompound() && stack.getTagCompound()
            .hasKey("uuid");
        if (legacy || stats.bytes() == 0) {
            lines.add(
                EnumChatFormatting.RED + translateToLocal(legacy ? "applied_tic.legacy" : "applied_tic.unknown_part"));
            if (CellStats.toolTag(stack)
                .hasKey("ToolLevel") && !GuiScreen.isCtrlKeyDown()) lines.add("");
            return;
        }

        var root = stack.getTagCompound();
        var tag = CellStats.toolTag(stack);
        boolean shift = GuiScreen.isShiftKeyDown();
        boolean ctrl = GuiScreen.isCtrlKeyDown();

        addCellSummary(stack, root, stats, lines, shift, ctrl);

        // Iguana inserts its native level and XP text at the first blank line.
        if (tag.hasKey("ToolLevel") && !ctrl) lines.add("");

        addModifierLines(tag, lines);

        if (shift) {
            addDetailedStats(tag, stats, lines);
        } else {
            lines.add(keyHint("tictooltips.hold.key.for.stats", "applied_tic.hold.stats", SHIFT_KEY));
        }
        if (!ctrl) {
            lines.add(keyHint("tictooltips.hold.key.for.materials", "applied_tic.hold.materials", CTRL_KEY));
            if (CellStats.storedTypes(root) > 0) {
                lines.add(EnumChatFormatting.GRAY + GuiText.HoldCtrlForContents.getLocal());
            }
        }

        if (advanced && root.hasKey("CellId")) {
            lines.add(
                EnumChatFormatting.DARK_GRAY + translateToLocalFormatted("applied_tic.id", root.getString("CellId")));
        }
    }

    private static void addCellSummary(ItemStack stack, NBTTagCompound root, CellStats stats, List<String> lines,
        boolean shift, boolean ctrl) {
        int types = CellStats.storedTypes(root);
        long items = Math.max(0, root.getLong("ic"));
        long bytes = stats.usedBytes(items, types);
        var limits = ItemRegistry.itemCell.getCellRestrictionData(stack);
        int maxTypes = limits.restrictionTypes == 0 ? stats.types() : limits.restrictionTypes;
        lines.add(usage(bytes, stats.bytes(), GuiText.BytesUsed));
        lines.add(usage(types, maxTypes, GuiText.Types));
        if (bytes > stats.bytes() || types > maxTypes
            || limits.restrictionAmount > 0 && items > limits.restrictionAmount) {
            lines.add(EnumChatFormatting.GOLD + translateToLocal("applied_tic.overfull"));
        }

        if (ctrl) addMaterials(CellStats.toolTag(stack), lines);
        boolean preview = types > 0 && (ctrl || types == 1 && maxTypes == 1);
        // Avoid constructing an inventory and scanning all 63 filter slots for an unconfigured cell.
        if (preview || root.hasKey("list") || root.hasKey("upgrades")) {
            var inventory = AEApi.instance()
                .registries()
                .cell()
                .getCellInventory(stack, null, ITEM_STACK_TYPE);
            if (inventory instanceof ItemCellInventoryHandler handler) {
                if (preview) addContents(handler, lines, ctrl);
                if (handler.isPreformatted()) addPartition(handler, lines, shift);
                addCards(handler, lines, shift);
            }
        }
        if (!limits.isReset()) {
            lines.add(GuiText.Restricted.getLocal());
            if (shift) {
                if (limits.restrictionTypes != 0) lines.add(GuiText.MaxTypes.getLocal(limits.restrictionTypes));
                if (limits.restrictionAmount != 0)
                    lines.add(GuiText.MaxItems.getLocal(formatNumber(limits.restrictionAmount)));
            }
        }
    }

    private static String usage(long used, long limit, GuiText unit) {
        return (used > limit ? EnumChatFormatting.RED : EnumChatFormatting.WHITE) + formatNumber(used)
            + EnumChatFormatting.GRAY
            + " "
            + GuiText.Of.getLocal()
            + " "
            + EnumChatFormatting.DARK_GREEN
            + formatNumber(limit)
            + " "
            + EnumChatFormatting.GRAY
            + unit.getLocal();
    }

    private static void addContents(ItemCellInventoryHandler handler, List<String> lines, boolean ctrl) {
        var contents = handler.getAvailableItems(ITEM_STACK_TYPE.createPrimitiveList(), IterationCounter.fetchNewId());
        if (contents.isEmpty()) {
            lines.add(EnumChatFormatting.GRAY + translateToLocal("applied_tic.preview.unavailable"));
        } else if (!ctrl) {
            lines.add(
                GuiText.Contains.getLocal() + ": "
                    + contents.getFirstItem()
                        .getDisplayName());
        } else {
            for (var item : contents) {
                String amount = ReadableNumberConverter.INSTANCE.toWideReadableForm(item.getStackSize());
                lines.add("  " + item.getDisplayName() + " x" + amount);
            }
        }
    }

    private static void addPartition(ItemCellInventoryHandler handler, List<String> lines, boolean shift) {
        var cell = handler.getCellInv();
        if (handler.getPartitionList() instanceof OreFilteredList) {
            lines.add(GuiText.PartitionedOre.getLocal() + " : " + cell.getOreFilter());
        } else {
            String policy = (handler.getIncludeExcludeMode() == IncludeExclude.WHITELIST ? GuiText.Included
                : GuiText.Excluded).getLocal();
            String precision = (handler.isFuzzy() ? GuiText.Fuzzy : GuiText.Precise).getLocal();
            lines.add(GuiText.Partitioned.getLocal() + " - " + policy + ' ' + precision);
            if (shift) {
                var config = cell.getConfigAEInventory();
                var filters = new ArrayList<String>();
                for (int i = 0; i < config.getSizeInventory(); i++) {
                    var entry = config.getAEStackInSlot(i);
                    if (entry != null) filters.add(entry.getDisplayName());
                }
                lines.add(GuiText.Filter.getLocal() + " (" + filters.size() + "/" + config.getSizeInventory() + "):");
                lines.addAll(filters);
            }
        }
        if (handler.getSticky()) lines.add(GuiText.Sticky.getLocal());
    }

    private static void addCards(ItemCellInventoryHandler handler, List<String> lines, boolean shift) {
        var upgrades = handler.getCellInv()
            .getUpgradesInventory();
        boolean header = false;
        for (int i = 0; i < upgrades.getSizeInventory(); i++) {
            var card = upgrades.getStackInSlot(i);
            if (card == null || !(card.getItem() instanceof IUpgradeModule)) continue;
            if (!header) {
                lines.add(GuiText.UpgradesInstalled.getLocal() + (shift ? ":" : ""));
                if (!shift) return;
                header = true;
            }
            lines.add(" - " + card.getDisplayName());
        }
    }

    private static void addModifierLines(NBTTagCompound tag, List<String> lines) {
        addUpgradeLine(tag, INDEXING, lines);
        addUpgradeLine(tag, COMPRESSION, lines);
        addUpgradeLine(tag, EFFICIENCY, lines);
    }

    private static void addUpgradeLine(NBTTagCompound tag, CellModifier.Upgrade upgrade, List<String> lines) {
        int level = upgrade.level(tag);
        if (level <= 0) return;
        lines.add(upgrade.color() + translateToLocal("modifier.toolstation." + upgrade.key()) + " " + roman(level));
    }

    private static void addMaterials(NBTTagCompound tag, List<String> lines) {
        var housing = TConstructRegistry.getMaterial(tag.getInteger("Head"));
        var core = TConstructRegistry.getMaterial(tag.getInteger("Handle"));
        if (housing != null) {
            lines.add(
                EnumChatFormatting.GRAY + translateToLocalFormatted(
                    "applied_tic.housing",
                    housing.style() + housing.prefixName() + EnumChatFormatting.RESET));
        }
        if (core != null) {
            lines.add(
                EnumChatFormatting.GRAY + translateToLocalFormatted(
                    "applied_tic.core",
                    core.style() + core.prefixName() + EnumChatFormatting.RESET));
        }
    }

    private static void addDetailedStats(NBTTagCompound tag, CellStats stats, List<String> lines) {
        lines.add(
            EnumChatFormatting.GRAY + translateToLocalFormatted(
                "applied_tic.base",
                EnumChatFormatting.WHITE + formatNumber(stats.baseBytes()) + EnumChatFormatting.GRAY,
                EnumChatFormatting.WHITE + formatNumber(stats.multiplier()) + EnumChatFormatting.GRAY));
        lines.add(
            EnumChatFormatting.GRAY + translateToLocalFormatted(
                "applied_tic.cost",
                EnumChatFormatting.WHITE + formatNumber(stats.bytesPerType()) + EnumChatFormatting.GRAY,
                EnumChatFormatting.WHITE + formatNumber(stats.itemsPerByte()) + EnumChatFormatting.GRAY));
        lines.add(
            EnumChatFormatting.GRAY + translateToLocalFormatted(
                "applied_tic.idle",
                EnumChatFormatting.WHITE + formatNumber(stats.idleDrain()) + EnumChatFormatting.GRAY));
        int modifiers = tag.getInteger("Modifiers");
        if (modifiers > 0) {
            lines.add(
                EnumChatFormatting.GRAY + translateToLocal("gui.toolstation18")
                    + EnumChatFormatting.WHITE
                    + formatNumber(modifiers));
        }
    }

    private static String roman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            default -> String.valueOf(level);
        };
    }

    public static void drawStats(ItemStack stack, int x, int y) {
        var font = Minecraft.getMinecraft().fontRenderer;
        var stats = CellStats.of(stack);
        var tag = CellStats.toolTag(stack);
        String title = translateToLocal("tool.ticstoragecell");
        font.drawStringWithShadow(
            EnumChatFormatting.UNDERLINE + title,
            x + 55 - font.getStringWidth(title) / 2,
            y + 8,
            0xFFFFFF);

        int top = y + 28;
        for (var line : List.of(
            translateToLocalFormatted(
                "applied_tic.panel.base",
                formatNumber(stats.baseBytes()),
                formatNumber(stats.multiplier())),
            translateToLocalFormatted("applied_tic.panel.bytes", formatNumber(stats.bytes())),
            translateToLocalFormatted("applied_tic.panel.types", formatNumber(stats.types())),
            translateToLocalFormatted("applied_tic.panel.index", formatNumber(stats.bytesPerType())),
            translateToLocalFormatted("applied_tic.panel.density", formatNumber(stats.itemsPerByte())),
            translateToLocalFormatted("applied_tic.idle", formatNumber(stats.idleDrain())))) {
            font.drawString(line, x, top, 0xFFFFFF);
            top += 10;
        }

        top += 10;
        int modifiers = tag.getInteger("Modifiers");
        if (modifiers != 0) {
            font.drawString(translateToLocal("gui.toolstation18") + formatNumber(modifiers), x, top, 0xFFFFFF);
            top += 10;
        }
        int indexing = INDEXING.level(tag);
        int compression = COMPRESSION.level(tag);
        int efficiency = EFFICIENCY.level(tag);
        if (indexing > 0 || compression > 0 || efficiency > 0) {
            font.drawString(translateToLocal("gui.toolstation17"), x, top, 0xFFFFFF);
            top += 10;
            top = drawModifierEntry(font, x, top, INDEXING, indexing);
            top = drawModifierEntry(font, x, top, COMPRESSION, compression);
            drawModifierEntry(font, x, top, EFFICIENCY, efficiency);
        }
    }

    private static int drawModifierEntry(FontRenderer font, int x, int y, CellModifier.Upgrade upgrade, int level) {
        if (level <= 0) return y;
        font.drawString(
            "- " + upgrade.color()
                + translateToLocal("modifier.toolstation." + upgrade.key())
                + " ("
                + level
                + "/"
                + upgrade.limit()
                + ")",
            x,
            y,
            0xFFFFFF);
        return y + 10;
    }
}
