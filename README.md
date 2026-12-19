# Applied TiC

[简体中文](README_zh_CN.md)

Applied TiC bridges **Tinkers' Construct** and **Applied Energistics 2** for Minecraft 1.7.10 (GT New Horizons), allowing you to assemble customizable ME item storage cells from Tinkers' Construct parts and AE2 storage components.

## Features

- **Material-driven capacity & types**: The Storage Housing and Storage Core materials determine the cell's base byte capacity (from effective durability) and maximum item types (from combined harvest levels, up to 63 types).
- **Tiered component multipliers**: Inscribe any AE2 item storage component (`1k` to `16384k`) into an Inscribed ME Storage Component to scale the cell's capacity.
- **Tool Forge modifiers**: Customize cells with dedicated Tinkers' Construct modifiers (up to level 2 each):
  - **Indexing** (*Calculation Processor + 1k ME Storage Component*): Reduces byte overhead per stored item type.
  - **Compression** (*Engineering Processor + 4k ME Storage Component*): Increases items stored per byte (`8` → `9` → `10`).
  - **Efficiency** (*Logic Processor + Fluix Pearl*): Reduces idle AE/t power drain.
- **Full AE2 cell support**: Compatible with AE2 Cell Workbench partitioning, cell restrictions, and Upgrade Cards (Fuzzy, Inverter, Ore Filter, Sticky, Void Overflow, Distribution).
- **Modpack integration**: Respects Iguana Tinker Tweaks material restrictions and tool leveling (cells gain XP as items are inserted), and supports TGregworks part conversion recipes.

## Crafting

1. **Create Patterns**: Craft the **Storage Housing Pattern**, **Storage Core Pattern**, and **Storage Component Stencil** at a Stencil Table.
2. **Fabricate Parts**: Shape the Storage Housing (cost: 2 ingots / 4 pattern units) and Storage Core (cost: 1 ingot / 2 pattern units) in a Part Builder, or cast them on a Casting Table using their metal casts.
3. **Inscribe the Component**: Place the reusable **Storage Component Stencil** in the top slot of an Inscriber and an AE2 item storage component in the middle slot (leave the bottom slot empty).
4. **Assemble the Cell**: In a **Tool Forge**, select **TiC Storage Cell** and place the **Storage Housing**, **Storage Core**, and **Inscribed Storage Component** from top to bottom.
   - Hold **Shift** over a cell to view detailed statistics and installed upgrades.
   - Hold **Ctrl** to inspect the housing and core materials.

## World Storage & Upgrading

Cell inventories are stored atomically with CRC32 verification under `<world>/applied_tic/tic_cells/*.atc`. Always include this directory when backing up or migrating a world.

## Requirements

- Minecraft 1.7.10 (Forge 10.13.4.1614+)
- GTNHLib `0.11.58+`
- Tinkers' Construct (GTNH)
- Applied Energistics 2 Unofficial (GTNH)
- UniMixins

## License

See [LICENSE](LICENSE).
