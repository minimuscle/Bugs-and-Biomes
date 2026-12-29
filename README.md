# Bugs and Biomes

Bugs and Biomes is a NeoForge mod for Minecraft Java Edition 1.21.1.

Craft the Entomologist Field Guide from one vanilla book, or find it in the Bugs and Biomes creative tab. The Journal links to the species and biome indexes and shows your research progress. The guide remembers the current spread and filters while you stay connected. Ribbon bookmarks are saved locally across sessions.

- **Species** searches known names, scientific names and habitats. Combine group, biome, rarity, research and bookmark filters. Select a specimen to rotate its model with the arrows. Click the ribbon to save it.
- **Research** tracks the next level and opens a list of discovered species with work remaining.
- **Crafting** searches the world's crafting recipes for the mod and the vanilla spyglass. Select a recipe for ingredients and its handbook link.
- **Handbook** covers catching, research, breeding, attraction structures, exhibits, armour and trading.

## Develop

Point `JAVA_HOME` at a JDK 21 installation. Both development and gameplay require Java 21.

- Run `./gradlew runClient` to start a development client. The NeoForge client uses `run/neoforge`. Place compatible development mods in `run/neoforge/mods`.
- Run `./gradlew build` to produce `build/libs/bugs-and-biomes-0.1.0.jar`.
- On Windows, use `gradlew.bat` in place of `./gradlew`.

Install NeoForge 21.1.268 for Minecraft 1.21.1 on both client and server. Put the built JAR in each `mods` folder. The field guide is built in. If upgrading from the previous book system, craft a new guide with one book. Discovery advancements carry over.

## Entomologist villagers

An unemployed adult villager can claim an Examination Table during working hours. Both halves share one job site. Their field hat has a brass lens, and their butterfly pin progresses through stone, iron, gold, emerald and diamond.

Look for the monarch banner and copper-trimmed conservatory in newly generated plains, desert, savanna, taiga and snowy villages. Each village can generate at most one cottage. Its house selection weight is 12 in plains, desert, savanna and taiga villages, and 3 in snowy villages. Some villages will have none. A cottage contains a specimen dome, a Breeding Terrarium, an Examination Table and a supply chest with a Field Guide. Its Habitat Core registers a small collection when the building first loads. Snowy cottages use northern grasshoppers from the snowy taiga.

| Rank | First offer | Second offer |
| --- | --- | --- |
| Novice | 12 string for 1 emerald | 3 emeralds for a Bug Net |
| Apprentice | 1 ladybug for 1 emerald | 2 emeralds for 8 Insect Mesh |
| Journeyman | 4 wing scales for 2 emeralds | 5 emeralds for a Bug Dome |
| Expert | 5 chitin for 3 emeralds | 9 emeralds for a UV Lamp |
| Master | 16 emeralds for a Breeding Terrarium | 20 emeralds for a Habitat Core |

These are base prices before villager discounts and demand. Regenerate the templates with `python3 tools/village/cottages.py` and the profession overlays and banner with `node tools/village/outfit.mjs`.

## Field research

Hold a vanilla spyglass on the same unobstructed bug within 32 blocks for 1.5 seconds. With Observation Goggles installed on your equipped helmet, simply look at the bug for the same duration. Observation reveals the guide entry independently of catching. A previously caught bug still needs observation before examination. You can release it to observe it.

Craft an Examination Table and the four copper instruments using the guide's Crafting tab. Upgrade at a smithing table using paper as the template, the instrument as the base, and the new material. Copper upgrades to iron or gold, either upgrades to diamond, and diamond upgrades to netherite. Copper lasts 16 uses, iron and gold 32, diamond 64 and netherite 256. Gold works twice as fast as iron. Repair with the matching material at an anvil.

Place a caught bug in the upper slot. Shift-click to load tools. Select a tool with left-click, choose a highlighted region on the specimen and press Examine. Right-click removes a tool. The turn button flips the model. Each new feature costs one use in survival and adds one finding to your shared research level across all species. Every eight findings adds a level, up to level 5. Click the mode button to cycle through unlocked options. Hover over the field note squares in the guide for recorded features.

- Level 1 reveals target regions. Level 2 suggests tools.
- Level 3 unlocks Assisted mode, which selects a tool for the region you choose.
- Level 5 unlocks Automatic mode. It examines all remaining features, returns the specimen to the output slot and waits for the next one. Feed specimens from above, tools from the sides and extract finished specimens below. Processing pauses for a redstone signal, an offline researcher, a missing tool or a specimen that the researcher has not observed. Press Stop to cancel.

## Dissection Table

Search Crafting for the two-block Dissection Table and its four instruments. The recipe uses one diamond, two iron ingots, a cauldron and four planks. Tools follow the examination upgrade and durability rules.

Finish all four examinations for a species first. Use the guide's Needs dissection filter to find eligible species with incomplete dissection notes. Load a caught specimen, choose a region and use the matching tool. The scalpel reveals the digestive tract, forceps reveal wing scales or covers, scissors reveal leg joints and the probe reveals the nerve cord.

Press Dissect and then Confirm. One bug becomes a prepared specimen for all four steps. You can move the tray or resume later, but you cannot release the bug. Each step costs one tool use in survival. Only new discoveries add research points. The species page shows each finding. A green tick in the index marks a fully researched species.

The final step yields two materials determined by species. Fully examine a species to see the yield. Assisted unlocks at level 3. At level 5, confirming Automatic also authorises future inputs until you press Stop. Clear incompatible outputs when changing species. As with examination, feed bugs from above, supply tools from the sides and collect materials below.


## Insect gear

Open Crafting in the Field Guide, choose the Insect gear category. Fully dissect the listed species to reveal its recipe. Each completed dissection of that species has an independent 25% chance to add its special part in the third output slot. The two normal materials are still guaranteed. Hoppers can extract all three. Keep the bonus slot clear or leave space for another matching part. Craft gear at a normal crafting table. Each item has 256 durability and can be repaired with its special part at an anvil.

| Item | Species | Special part | Use | Cooldown |
|---|---|---|---|---|
| Spider Silk Grappling Hook | Golden Silk Orb Weaver | Silk Spinneret | Hold use to pull towards a solid surface up to 24 blocks away. Release to coast. Fall damage applies after release. | 1 s |
| Bombardier Beetle Cannon | Bombardier Beetle | Reaction Chamber | Spray a cone up to 8 blocks. Hits deal 10 base damage, knock targets back and set them alight for 3 seconds. No ammunition. | 4 s |
| Cicada Horn | Periodical Cicada | Cicada Tymbal | Highlight living targets through walls for 8 seconds within 24 blocks. Hostiles within 12 blocks also suffer Slowness III and Weakness I for 4 seconds. | 15 s |
| Locust Flute | Desert Locust | Locust Wing | Send up to six locusts to harvest up to 24 ripe crops within 8 blocks. Collect drops in the field and replant manually. | 10 s |
| Ant Colony Staff | Leafcutter Ant | Royal Pheromone | Send up to six ants to retrieve accessible dropped stacks within 12 blocks. They respect pickup delays and item ownership. | 8 s |

Workers last up to 7.5 seconds and cannot be captured or researched. Ants move the original drops, so items stay in the world if the trip fails or your inventory is full.

## Armour

Craft Field armour at a crafting table using leather, silk and chitin. Picking up chitin unlocks all four recipes. Use either half of an Armour Station to upgrade a piece. Insert the armour on the left, then add the materials in the order shown below. Taking the output spends the listed amounts and retains names, enchantments and damage points. Closing the station leaves the inputs in place. Both halves share the same inventory. Breaking either half drops the remaining inputs and one station. With JEI installed, click the station arrow to browse all upgrades or look up recipes and uses on an individual item.

| Upgrade | Materials | Helmet | Chestplate | Leggings | Boots |
| --- | --- | --- | --- | --- | --- |
| Field to Chitin | Chitin + Shell Fragment | 5 + 2 | 8 + 4 | 7 + 3 | 4 + 2 |
| Chitin to Reinforced | Reinforced Shell + Mandible | 1 + 2 | 2 + 4 | 2 + 3 | 1 + 2 |
| Reinforced to Iridescent | Iridescent Scales + Sensory Fibre | 4 + 1 | 8 + 2 | 6 + 2 | 4 + 1 |

Repair pieces at an anvil using Silk for Field, Chitin for Chitin, Reinforced Shell for Reinforced and Iridescent Scales for Iridescent.

### Armour traits

Craft a trait at a regular bench with one copper ingot, one Silk and the extra ingredients listed below, in any arrangement. Picking up Silk unlocks the recipes. Open the Traits tab at the Armour Station, insert a compatible piece and the trait, then press Apply. With the trait input empty, use the minus button beside an installed trait to recover it. The armour stays in place when switching tabs.

Field, Chitin, Reinforced and Iridescent pieces hold one, two, three and four distinct traits respectively. Each piece has five choices. Upgrading preserves installed traits. Each trait adds a visible model part and a matching coloured mark on the inventory icon.

| Piece | Trait | Minimum tier | Extra ingredients | Effect | Appearance |
| --- | --- | --- | --- | --- | --- |
| Helmet | Sensory | Field | Compound Lens + Pheromone Gland | +1 entity reach | Gold antennae |
| Helmet | Air Reserve | Field | Air Sac + Clear Membrane | +2 oxygen bonus | Cyan respirator |
| Helmet | Diving Lens | Chitin | Compound Lens + Waterproof Wax | +40% submerged mining speed | Blue goggles |
| Helmet | Long Reach | Reinforced | Sensory Fibre + Grasping Claw | +1 block reach | Violet brow crest |
| Helmet | Observation Goggles | Chitin | 2 Compound Lenses + Green Dye | Observe bugs without a spyglass | Green goggles |
| Chestplate | Hard Shell | Field | Shell Fragment + Chitin | +2 armour toughness | Green shoulder plates |
| Chestplate | Heat Guard | Chitin | Reflective Hairs + Wax Coating | Reduces fire damage by 30% | Orange forearm bands |
| Chestplate | Gliding | Reinforced | Wing Membrane + Prismatic Scales | Sneak in midair to glide forward | Folded blue wings |
| Chestplate | Vitality | Field | Nectar Sac + Pollen | +1 maximum heart | Ruby chest gem |
| Chestplate | Free Flight | Iridescent | Elytra + 2 Iridescent Scales + 2 Wing Membranes | Double-tap jump to toggle creative flight | Violet wings |
| Leggings | Anchor | Field | Grasping Claw + Shell Rings | +10% knockback resistance | Bronze hip plates |
| Leggings | Swimmer | Field | Air Sac + Wing Membrane | +40% water movement efficiency | Teal thigh fins |
| Leggings | Sure Footed | Chitin | Adhesive Pads + Shell Rings | Halves movement penalties on slowing blocks | Gold knee guards |
| Leggings | Stalker | Reinforced | Golden Silk + Scent Gland | +20% sneaking speed | Purple belt clasp |
| Leggings | Quick Stride | Iridescent | Spring Fibre + Sensory Fibre | +10% walking speed on land, stacks with Swiftness | Amber chevrons |
| Boots | Swiftness | Field | Spring Fibre + Wing Scales | +10% movement speed | Mint boot stripes |
| Boots | Cushioned | Field | Silk + Adhesive Pads | +3 blocks of safe falling | Padded soles |
| Boots | Leap | Chitin | Spring Fibre + Resonator | +0.1 jump strength | Lime heel springs |
| Boots | Climber | Reinforced | Mandible + Adhesive Pads | +0.5 block step height | Copper toe claws |
| Boots | Soft Landing | Iridescent | Air Sac + Iridescent Scales | No fall damage, compatible with Climber | Sky-blue ankle fins |

## Breeding Terrarium

Craft a Breeding Terrarium with three glass blocks across the top, glass on either side of a flower pot in the middle and three planks along the bottom. Face the gold latch. Supply two captured bugs of the same species from above, feed from the left and collect offspring on the right. A hopper beside the right face receives offspring automatically. Keep the block below free for the habitat of your choice.

Open the species spread and read the Breeding section. Full examination reveals food and normal breeding time. Full dissection reveals the block that doubles breeding speed. With either parent in place, the terrarium shows your own discoveries. Hover over the food hint for the normal cycle time. Any breeding ingredient can go in the food slot. A mismatched ingredient shows “Wrong food” and pauses the cycle without consuming food or losing progress. You can also experiment before researching. Try two Monarch Butterflies with a dandelion on a grass block for a one-minute cycle. All Nether species eat nether wart and all End species eat chorus fruit.

Common through legendary cycles take 2, 5, 10, 20 and 40 minutes respectively at normal speed. Each completed cycle uses one food and produces one captured bug. Both parents stay. A redstone signal, missing food, an occupied output or an unloaded chunk pauses breeding. Removing a parent resets progress. Changing the base changes speed immediately without losing progress.

## Defensive behaviour

Spiders (including the giant whip spider), scorpions, centipedes, bees, wasps, hornets, ants, mantises, giant water bugs and wheel bugs retaliate only after a player damages them. Only the injured bug responds, targeting the last player who hurt it. It stops after 10 seconds or beyond 16 blocks. Each close-range hit deals 2 base damage with a 1.5-second cooldown. Peaceful difficulty, Creative and Spectator players are exempt.

## Living exhibits

In the Field Guide, choose **Living exhibits** in Crafting for the Habitat Core and decorations. Build a closed room with full blocks, glass or Insect Mesh. Insect Mesh connects like a thin glass pane and still seals the exhibit. Doors, trapdoors and fence gates seal the room even when open. Set the core into the floor with a clear block above it, right-click, enter a name and choose **Register habitat**. The scan follows connected spaces in six directions. All chunks need to be loaded. The scan stops at 16,384 interior blocks and refuses overlapping rooms.

Release captured bugs inside to register them. Every eight connected interior blocks allow one resident, rounded down with a minimum of one and a maximum of 128. A full room leaves the bug in your hand. Catching a resident frees its slot. All species are welcome and there are no food, quality or maintenance requirements.

Inspecting the core or releasing a bug rechecks the enclosure. Use **Show boundary** to see the registered edges for 15 seconds. A failed scan keeps the old boundary and blocks new releases there. Repair the room and rescan. Shrinking the room preserves existing bugs even above capacity. Registered residents stay protected even if a wall breaks. Breaking the core ends containment and gives residents a fresh minute of protection. A replacement core counts already released bugs inside.

Place an Information Plaque inside the exhibit for a read-only resident list. Hover over a species to see your findings. Butterflies can visit a Butterfly Feeder, beetles a Beetle Jelly Stand, and bees a Miniature Insect Hotel. A Hollow Log, Hanging Branch or sunlit Basking Rock gives residents additional resting spots.

## Attraction structures

Aim at the ground, open **Handbook → Attraction structures**, select a habitat and choose **Show blueprint**. Use the arrows to step through layers and **Turn** to rotate both previews. Materials appear below the build. Blue outlines show missing blocks, red marks obstructions, green confirms placement and gold marks the activation block. Right-click that block with an Entomologist’s Hammer to assemble the habitat. The guide includes recipes for the hammer and UV Lamp.

| Habitat | Hammer target | Optional booster |
| --- | --- | --- |
| Moth Light Sheet | UV Lamp | Glowstone dust |
| Butterfly Feeding Station | Empty barrel | Honey bottle |
| Deadwood Habitat | Top oak log | Brown mushroom |
| Insect Hotel | Middle hay bale | Honeycomb |
| Predator Bait Station | Iron bars | Rotten flesh |
| Dragonfly Pond | Stone bricks | Seagrass |
| Foliage Garden | Centre dirt | Bone meal |

Right-click the finished structure to inspect it. The survey samples nearby sites and shows eligible species counts by rarity. Use the booster on the structure for 50% more attraction attempts for 20 minutes. Same-type structures within 64 blocks do not stack. Sneak and right-click with the hammer to restore the build. Breaking a part dismantles the structure and drops materials.

The sheet lights up and attracts all local butterfly and moth species from tick 13000 until 23000. This includes normally daytime butterflies. The feeding station runs from tick 0 until 12000. Both follow the world clock, including in dimensions with fixed skies. Habitat spawns favour rarer species and respect biome, dimension, weather, habitat and population limits.

## Natural populations

The roster includes 150 Overworld, 30 Nether and 20 End species. Each species has a permanent item and entity ID. Existing saves keep their research, caught bugs and displays. The original Ladybug now spawns in Plains. Open a known specimen in the guide to see its tier, activity and habitat conditions.

Every 40 ticks the server samples up to six nearby loaded sites per active player, stopping after one group roll. It respects animal spawning and the mob spawning gamerule. Wild population is limited to 24 around a player within a 64-block box radius. Released bugs never count towards wild population or rarity caps. Outside a registered exhibit they get 1,200 active ticks (one minute) of protection, then follow normal distance and inactivity despawn rules. Time spent in unloaded chunks pauses the countdown. The mod uses its own population checks instead of the vanilla passive animal pool.

| Find tier | Relative weight | Group size | Regional cap per species |
|---|---:|---:|---:|
| Common | 80 | 2–5 | Local population limit |
| Uncommon | 40 | 1–3 | Local population limit |
| Rare | 16 | 1–2 | Local population limit |
| Epic | 4 | 1 | 2 |
| Legendary | 1 | 1 | 1 |

Weights compete among eligible species. Below 80 total weight the remainder is a chance of no spawn. Each group member needs its own suitable spot. Exposed Overworld locations check day or night as well as brightness. Light starts at 9. In the End open sky also qualifies for light-active species, while dark-active bugs check local light. Aquatic species start on water surfaces.

### Updating the roster

The runtime reads `src/main/resources/bugsandbiomes-species.json`. The editable inputs are in `tools/wildlife`. Keep existing row order and IDs stable. Add its food and preferred block to `src/main/resources/bugsandbiomes-breeding.json`. Append a species to `roster.tsv` and a matching palette and marking pattern to `designs.txt`. Run `node tools/wildlife/install.mjs` from the project root. Each completed species is written to the catalogue after its resources are checked. Rerunning resumes at the next row. Use `REMAKE=1 node tools/wildlife/install.mjs` to regenerate existing rows after editing the inputs. Hand-built models and textures for the original sixteen are preserved.
