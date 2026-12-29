package bugsandbiomes.client;

/** The handbook index and its contextual crafting links share the same order. */
enum GuideChapter {
    START("Getting started", "entomologist_field_guide",
            "Observe a bug or catch it to add it to your Species Index. Dark silhouettes are still undiscovered.",
            "Bookmark a species with its ribbon. Search by name, scientific name or habitat. The biome index helps you plan a trip."),
    CATCH("Catching bugs", "bug_net",
            "Watch a bug with a spyglass or Observation Goggles for 1.5 seconds within 32 blocks. Catching alone does not count as observation.",
            "Swing a Bug Net at close range with a free slot. Use the bug on a block to release it, or put it in a Bug Dome for display."),
    STUDY("Examination", "examination_table",
            "Observe the species first. Add a specimen and tools. Pick a tool, select a region and press Examine. Right-click to remove a tool.",
            "Level 1 shows regions, 2 suggests tools, 3 unlocks Assisted and 5 Automatic. Smith tools with paper, the tool and an upgrade material."),
    DISSECT("Dissection", "dissection_table",
            "Fully examine the species before dissecting it. Use a scalpel, forceps, scissors and probe to record four internal findings.",
            "Dissection consumes specimens. Collect the materials and check the species page for discoveries. Stop Automatic mode to save remaining bugs."),
    BREED("Breeding", "breeding_terrarium",
            "Face the latch. Add two parents of the same species from above, feed from the left and collect offspring on the right. Wrong food pauses the cycle.",
            "Examine to learn food and time. Dissect to reveal the block that doubles speed beneath the terrarium. Nether bugs eat nether wart, End bugs eat chorus fruit."),
    BUILD("Attraction structures", "entomologists_hammer",
            "Build in the right biome. Aim at the ground before opening the guide to pin a blueprint. Blue marks missing blocks, red obstructions and green correct blocks.",
            "Use the hammer on the gold target. Sneak and use it to restore the blocks. Boosters improve local spawning while the structure is active."),
    EXHIBIT("Living exhibits", "habitat_core",
            "Enclose a room with solid blocks, glass or Insect Mesh. Set the core in the floor with air above. Name and register the habitat before releasing bugs.",
            "Allow one bug per eight interior blocks (1 to 128). Residents stay without upkeep. Outside, released bugs can despawn after a minute. Use a plaque to see residents."),
    ARMOUR("Equipment & armour", "armour_station",
            "Craft Field armour from leather, silk and chitin. Insert it at an Armour Station and add materials in order. Take the upgraded piece to finish.",
            "Apply compatible traits in the Traits tab. Remove them with the minus button and an empty trait slot. Dissect special species for unique gear recipes."),
    TRADE("Villagers & trading", "examination_table",
            "Look for a butterfly banner and copper conservatory in villages. An unemployed adult villager can claim an Examination Table during work hours.",
            "Trade string, ladybugs, wing scales and chitin. Look for nets, mesh, domes and UV lamps. Masters sell Breeding Terrariums and Habitat Cores.");

    final String title, recipe, intro, advice;

    GuideChapter(String title, String recipe, String intro, String advice) {
        this.title = title;
        this.recipe = recipe;
        this.intro = intro;
        this.advice = advice;
    }
}
