# ClickFeeder

ClickFeeder is a client-side Fabric mod that lets you feed multiple animals with one right-click.

**Supported Minecraft versions** · 26.1, 26.1.1, 26.1.2, 26.2, 26.3, 26.4, 26.4.1

## Usage

Download the JAR from [GitHub Releases](https://github.com/Mxlted/ClickFeeder/releases/latest) or [Modrinth](https://modrinth.com/mod/clickfeeder) and place it in your Minecraft instance’s `mods/` folder.

Hold breeding food in your main hand and **right-click into the air**. For example, use wheat near cows or sheep.

- By default, each click feeds up to 20 adult animals in a 5-block radius. Animals you haven't fed recently go first, then the nearest.
- Animals must be visible and within normal interaction reach, even if you increase the search radius. Server rules can still block feeding.
- When a stack runs out, ClickFeeder switches to matching food in another hotbar slot or restocks from your inventory.
- If no animals qualify, the item works as usual.

## Settings

Install [Mod Menu](https://modrinth.com/mod/modmenu) and [Cloth Config](https://modrinth.com/mod/cloth-config) for the in-game settings screen. Both are optional.

You can also create or edit `config/clickfeeder.json` while Minecraft is closed. Saved settings still apply if you remove either mod.

| Setting | JSON key | Default |
| --- | --- | --- |
| Enabled | `enabled` | `true` |
| Search radius (1–8 blocks) | `feedRadius` | `5` |
| Animals per click (1–64) | `maxFeedsPerClick` | `20` |
| Switch hotbar slots | `switchHotbar` | `true` |
| Restock from inventory | `restockInventory` | `true` |
| Feed baby animals | `feedBabies` | `false` |
| Sneak to bypass | `sneakBypass` | `false` |
| Allowed mobs | `entities` | `["*"]` |
| Allowed foods | `foods` | `["*"]` |
| Extra feeding pairs | `extraPairs` | `[]` |

Enable **Sneak to bypass** to use food normally while sneaking.

### Feeding filters

By default, ClickFeeder checks which foods each animal accepts. In a mixed herd, wheat goes to cows and sheep, and carrots or potatoes go to pigs. Incompatible animals don't count toward the click limit.

To feed only pigs with their usual foods, use these settings in `config/clickfeeder.json`.

```json
{
  "entities": ["minecraft:pig"],
  "foods": ["#minecraft:pig_food"]
}
```

Both filters must match. Replace `*` with IDs or `#tags` to narrow either list. Omit a filter or use `["*"]` to leave it unrestricted. An empty `entities` or `foods` list blocks all feeding.

For custom server rules, add specific combinations to `extraPairs`, such as `["example:yak=#minecraft:cow_food"]`. Use a mob ID or tag on the left and an item ID or tag on the right. Both filters still apply. Only add pairs your server supports, since right-clicking a mob can trigger other actions. Each attempt counts toward the limit even if the server rejects it.

## Build from source

With JDK 25 installed, run the Gradle wrapper from the repository root.

- **Windows** `.\gradlew.bat build`
- **macOS and Linux** `sh ./gradlew build`

The mod JAR is written to `build/libs/clickfeeder-<version>.jar`.

---

[Report an issue](https://github.com/Mxlted/ClickFeeder/issues) · [MIT license](LICENSE)
