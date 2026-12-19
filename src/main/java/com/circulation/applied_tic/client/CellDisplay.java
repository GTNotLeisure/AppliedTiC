package com.circulation.applied_tic.client;

import static com.circulation.applied_tic.part.CellModifier.COMPRESSION;
import static com.circulation.applied_tic.part.CellModifier.EFFICIENCY;
import static com.circulation.applied_tic.part.CellModifier.INDEXING;
import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;
import static net.minecraft.util.StatCollector.translateToLocal;
import static net.minecraft.util.StatCollector.translateToLocalFormatted;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

import com.circulation.applied_tic.registry.ItemRegistry;
import com.circulation.applied_tic.storage.CellStats;

import appeng.api.AEApi;
import appeng.api.config.IncludeExclude;
import appeng.api.storage.ICellInventoryHandler;
import appeng.core.localization.GuiText;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import tconstruct.library.TConstructRegistry;

@SideOnly(Side.CLIENT)
public class CellDisplay {

    private CellDisplay() {}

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
        int types = CellStats.storedTypes(root);
        long items = Math.max(0, root.getLong("ic"));
        long bytes = stats.usedBytes(items, types);
        lines.add(usage("bytes", bytes, stats.bytes()));
        lines.add(usage("types", types, stats.types()));
        lines.add(
            translateToLocalFormatted(
                "applied_tic.base",
                formatNumber(stats.baseBytes()),
                formatNumber(stats.multiplier())));
        if (bytes > stats.bytes() || types > stats.types()) {
            lines.add(EnumChatFormatting.GOLD + translateToLocal("applied_tic.overfull"));
        }

        // Iguana inserts its native level and XP text at the first blank line.
        if (tag.hasKey("ToolLevel") && !GuiScreen.isCtrlKeyDown()) lines.add("");
        if (GuiScreen.isCtrlKeyDown()) {
            lines.add(
                translateToLocalFormatted(
                    "applied_tic.housing",
                    TConstructRegistry.getMaterial(tag.getInteger("Head"))
                        .prefixName()));
            lines.add(
                translateToLocalFormatted(
                    "applied_tic.core",
                    TConstructRegistry.getMaterial(tag.getInteger("Handle"))
                        .prefixName()));
        }
        boolean details = GuiScreen.isShiftKeyDown();
        if (details) {
            lines.add(translateToLocalFormatted("applied_tic.count", formatNumber(items)));
            lines.add(
                translateToLocalFormatted(
                    "applied_tic.cost",
                    formatNumber(stats.bytesPerType()),
                    stats.itemsPerByte()));
            lines.add(translateToLocalFormatted("applied_tic.idle", formatNumber(stats.idleDrain())));
            lines.add(translateToLocalFormatted("applied_tic.modifiers", tag.getInteger("Modifiers")));
            lines.add(
                translateToLocalFormatted(
                    "applied_tic.levels",
                    INDEXING.level(tag),
                    COMPRESSION.level(tag),
                    EFFICIENCY.level(tag)));
        } else {
            lines.add(EnumChatFormatting.DARK_GRAY + translateToLocal("applied_tic.hint"));
        }
        if (root.hasKey("list") || root.hasKey("upgrades") || root.hasKey("OreFilter")) {
            describeConfiguration(stack, lines, details);
        }
        var limits = ItemRegistry.itemCell.getCellRestrictionData(stack);
        if (!limits.isReset()) {
            lines.add(GuiText.Restricted.getLocal());
            if (details && limits.restrictionTypes > 0) lines.add(GuiText.MaxTypes.getLocal(limits.restrictionTypes));
            if (details && limits.restrictionAmount > 0)
                lines.add(GuiText.MaxItems.getLocal(formatNumber(limits.restrictionAmount)));
        }
        if (advanced && root.hasKey("CellId")) {
            lines.add(
                EnumChatFormatting.DARK_GRAY + translateToLocalFormatted("applied_tic.id", root.getString("CellId")));
        }
    }

    private static String usage(String key, long used, long limit) {
        var color = used > limit ? EnumChatFormatting.RED : EnumChatFormatting.WHITE;
        return translateToLocalFormatted(
            "applied_tic." + key,
            color + formatNumber(used) + EnumChatFormatting.GRAY,
            EnumChatFormatting.AQUA + formatNumber(limit) + EnumChatFormatting.GRAY);
    }

    private static void describeConfiguration(ItemStack stack, List<String> lines, boolean details) {
        var inventory = AEApi.instance()
            .registries()
            .cell()
            .getCellInventory(stack, null, ItemRegistry.itemCell.getStackType());
        if (!(inventory instanceof ICellInventoryHandler<?>handler)) return;
        var cell = handler.getCellInv();
        if (handler.isPreformatted()) {
            var filter = cell.getOreFilter();
            if (!filter.isEmpty()) {
                lines.add(GuiText.PartitionedOre.getLocal() + " " + filter);
            } else {
                var policy = handler.getIncludeExcludeMode() == IncludeExclude.WHITELIST ? GuiText.Included
                    : GuiText.Excluded;
                var precision = handler.isFuzzy() ? GuiText.Fuzzy : GuiText.Precise;
                lines.add(GuiText.Partitioned.getLocal() + " · " + policy.getLocal() + " " + precision.getLocal());
                if (details) {
                    var config = cell.getConfigAEInventory();
                    for (int i = 0; i < config.getSizeInventory(); i++) {
                        var entry = config.getAEStackInSlot(i);
                        if (entry != null) lines.add("  " + entry.getDisplayName());
                    }
                }
            }
        }
        var upgrades = cell.getUpgradesInventory();
        for (int i = 0; i < upgrades.getSizeInventory(); i++) {
            var card = upgrades.getStackInSlot(i);
            if (card == null) continue;
            if (!details) {
                lines.add(GuiText.UpgradesInstalled.getLocal());
                break;
            }
            lines.add("  " + card.getDisplayName());
        }
    }

    public static void drawStats(ItemStack stack, int x, int y) {
        var font = Minecraft.getMinecraft().fontRenderer;
        var stats = CellStats.of(stack);
        var tag = CellStats.toolTag(stack);
        String title = translateToLocal("tool.ticstoragecell");
        font.drawString(
            EnumChatFormatting.UNDERLINE + title,
            x + (110 - font.getStringWidth(title)) / 2,
            y + 8,
            0xFFFFFF);

        int top = y + 25;
        for (var line : List.of(
            translateToLocalFormatted(
                "applied_tic.panel.base",
                formatNumber(stats.baseBytes()),
                formatNumber(stats.multiplier())),
            translateToLocalFormatted("applied_tic.panel.bytes", formatNumber(stats.bytes())),
            translateToLocalFormatted("applied_tic.panel.types", stats.types()),
            translateToLocalFormatted("applied_tic.panel.index", formatNumber(stats.bytesPerType())),
            translateToLocalFormatted("applied_tic.panel.density", stats.itemsPerByte()),
            translateToLocalFormatted("applied_tic.idle", formatNumber(stats.idleDrain())),
            translateToLocalFormatted("applied_tic.modifiers", tag.getInteger("Modifiers")),
            translateToLocalFormatted("applied_tic.panel.indexing", INDEXING.level(tag)),
            translateToLocalFormatted("applied_tic.panel.compression", COMPRESSION.level(tag)),
            translateToLocalFormatted("applied_tic.panel.efficiency", EFFICIENCY.level(tag)))) {
            font.drawString(line, x, top, 0xFFFFFF);
            top += 12;
        }
    }
}
