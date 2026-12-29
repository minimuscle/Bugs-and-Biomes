package bugsandbiomes.client;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.Research;
import bugsandbiomes.habitat.Habitat;
import bugsandbiomes.habitat.Hammer;
import bugsandbiomes.Breeding;
import bugsandbiomes.Dissection;
import net.minecraft.nbt.CompoundTag;
import bugsandbiomes.SpeciesProfile;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.neoforged.fml.loading.FMLPaths;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Locale;

import bugsandbiomes.item.BugItem;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.Ingredient;

import static bugsandbiomes.client.GuideChapter.*;

public final class FieldGuideScreen extends Screen {
    private static final ResourceLocation PAPER = BugsAndBiomes.id("textures/gui/field_guide.png");
    private static final int INK = 0x382315;
    private static final Path BOOKMARKS = FMLPaths.CONFIGDIR.get().resolve("bugsandbiomes-bookmarks.txt");
    private static final int EDGE = 0xffb99662;
    private static final int PAGE_SIZE = 16;
    private static final int BIOMES_PER_PAGE = 6;

    private enum Realm {
        OVERWORLD("Overworld"), NETHER("Nether"), END("End");

        final String title;

        Realm(String title) {
            this.title = title;
        }
    }

    private static final String[] GROUPS = SpeciesProfile.GROUPS.toArray(String[]::new);
    private static final List<String> FILTERS = List.of("Any research status", "Discovered", "Undiscovered",
            "Unfinished research", "Needs observation", "Needs examination", "Needs dissection", "Fully researched");
    private static final String[] TABS = {"Journal", "Species", "Research", "Crafting", "Handbook"};
    private static final String[] ICONS = {"entomologist_field_guide", "blue_morpho", "gold_microscope",
            "entomologists_hammer", "minecraft:knowledge_book"};
    private static final int[] COLOURS = {0x30672f, 0x117678, 0xa46610, 0x923638, 0x345985};

    // Remember navigation only. Every opening uses a fresh server snapshot of the player's discoveries.
    private static final java.util.Map<net.minecraft.client.multiplayer.ClientPacketListener, Reading> READERS = new java.util.WeakHashMap<>();
    private static final class Reading {
        int tab, page, group, rarity, filter, category, recipePage, indexPage, habitatPage;
        Realm indexRealm = Realm.OVERWORLD;
        Realm filterRealm;
        String biome = "";
        boolean savedOnly, biomeIndex, fromBiome, building;
        String query = "", recipeQuery = "", selected = "", recipe = "", habitat = "";
        GuideChapter chapter = START;
        Habitat structure = Habitat.SHEET;
        int layer = -1, angle;
    }
    private final Reading book;
    private EditBox search, recipeSearch, activeSearch;
    private DomeDisplay display;
    private float rotation;
    private int menu = -1, menuPage;
    private Runnable previous, next;
    private List<GuideRecipe> recipes;
    private record Species(String path, int group, boolean known) {
        Realm realm() {
            return switch (SpeciesProfile.ALL.get(path).dimension()) {
                case "the_nether" -> Realm.NETHER;
                case "the_end" -> Realm.END;
                default -> Realm.OVERWORLD;
            };
        }
        String name() { return Component.translatable("item.bugsandbiomes." + path).getString(); }
        List<String> habitats() { return Arrays.asList(info("habitat").split(", ")); }
        String info(String key) { return Component.translatable("guide." + path + "." + key).getString(); }
        ResourceLocation texture() { return BugsAndBiomes.id("textures/item/" + path + ".png"); }
    }

    private record Control(int x, int y, int width, int height, Runnable action) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private final CompoundTag journal;
    private final List<Species> species = new ArrayList<>();
    private final List<Control> controls = new ArrayList<>();
    private final Set<String> bookmarks = new HashSet<>();
    private Realm menuRealm;
    private final java.util.Map<Realm, List<String>> habitats = new java.util.EnumMap<>(Realm.class);
    private float scale;
    private int left, top, pointerX, pointerY;
    private Component tooltip;
    private List<Component> statusTooltip;

    public static void open(List<String> caught, CompoundTag journal) {
        Minecraft.getInstance().setScreen(new FieldGuideScreen(caught, journal));
    }

    private FieldGuideScreen(List<String> caught, CompoundTag journal) {
        super(Component.translatable("item.bugsandbiomes.entomologist_field_guide"));
        this.journal = journal;
        book = READERS.computeIfAbsent(Minecraft.getInstance().getConnection(), ignored -> new Reading());
        for (var bug : SpeciesProfile.ALL.values()) {
            species.add(new Species(bug.id(), SpeciesProfile.GROUPS.indexOf(bug.group()),
                    caught.contains(bug.id()) || journal.getInt(bug.id()) != 0));
        }
        for (Realm realm : Realm.values()) {
            habitats.put(realm, species.stream().filter(bug -> bug.realm() == realm)
                    .flatMap(bug -> bug.habitats().stream()).distinct().sorted().toList());
        }
        try {
            if (Files.exists(BOOKMARKS)) bookmarks.addAll(Files.readAllLines(BOOKMARKS));
        } catch (IOException exception) {
            com.mojang.logging.LogUtils.getLogger().warn("Cannot load field guide bookmarks", exception);
        }
    }

    @Override
    protected void init() {
        // Cap the spread at twice the vanilla book's width of 192 GUI units.
        scale = Math.min(192f * 2f / 360f, 0.95f * Math.min(width / 376f, height / 260f));
        left = Math.round((width - 360 * scale) / 2);
        top = Math.round((height - 252 * scale) / 2);
        if (search == null) {
            search = input(72, "Search species...", book.query, value -> { book.query = value; book.page = 0; });
            recipeSearch = input(54, "Search recipes...", book.recipeQuery, value -> {
                book.recipeQuery = value;
                book.recipePage = 0;
            });
            recipes = GuideRecipe.load(minecraft.level);
        }
    }

    private EditBox input(int y, String hint, String query, java.util.function.Consumer<String> change) {
        var box = new EditBox(font, 40, y, 123, 10, Component.literal(hint));
        box.setBordered(false);
        box.setTextColor(INK);
        box.setHint(Component.literal(hint).withColor(0x765c40));
        box.setValue(query);
        box.setResponder(change);
        return box;
    }

    private void searchField(GuiGraphics graphics, EditBox box, float delta) {
        activeSearch = box;
        int y = box.getY() - 4;
        frame(graphics, 24, y, 144, 17, box.isFocused(), false);
        icon(graphics, "copper_magnifying_glass", 26, y + 2, 12);
        box.render(graphics, pointerX, pointerY, delta);
    }

    private boolean saved(Species bug) {
        return bookmarks.contains(bug.path);
    }

    private void toggleBookmark(Species bug) {
        if (!bookmarks.add(bug.path)) bookmarks.remove(bug.path);
        try {
            Files.write(BOOKMARKS, bookmarks);
        } catch (IOException exception) {
            com.mojang.logging.LogUtils.getLogger().warn("Cannot save field guide bookmarks", exception);
        }
    }

    private boolean control(int x, int y, int width, int height, Runnable action) {
        Control control = new Control(x, y, width, height, action);
        controls.add(control);
        return control.contains(pointerX, pointerY);
    }

    private void label(GuiGraphics graphics, String text, int x, int y) {
        graphics.drawString(font, text, x, y, INK, false);
    }

    private void heading(GuiGraphics graphics, String text, int centre, int y, int available) {
        Component title = Component.literal(text).withStyle(ChatFormatting.BOLD);
        float size = Math.min(1.22f, (float) available / font.width(title));
        graphics.pose().pushPose();
        graphics.pose().translate(centre, y, 0);
        graphics.pose().scale(size, size, 1);
        graphics.drawString(font, title, -font.width(title) / 2, 0, INK, false);
        graphics.pose().popPose();
    }

    private void fit(GuiGraphics graphics, String text, int x, int y, int width) {
        float size = Math.min(1, width / (float) Math.max(1, font.width(text)));
        graphics.pose().pushPose();
        graphics.pose().translate(x, y + (1 - size) * 4, 0);
        graphics.pose().scale(size, size, 1);
        label(graphics, text, 0, 0);
        graphics.pose().popPose();
    }

    private void paragraph(GuiGraphics graphics, String text, int x, int y, int width, int height) {
        float size = 1;
        var lines = font.split(Component.literal(text), width);
        while (lines.size() * 10 * size > height && size > .55f) {
            size -= .05f;
            lines = font.split(Component.literal(text), (int) (width / size));
        }
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(size, size, 1);
        int offset = 0;
        for (var line : lines) {
            graphics.drawString(font, line, 0, offset, INK, false);
            offset += 10;
        }
        graphics.pose().popPose();
    }

    private void title(GuiGraphics graphics, String text, int centre, int y) {
        heading(graphics, text, centre, y, 134);
        graphics.fill(centre - 60, y + 13, centre + 60, y + 14, 0xff946639);
        graphics.fill(centre - 2, y + 12, centre + 2, y + 15, 0xff946639);
    }

    private static ItemStack item(String id) {
        return BuiltInRegistries.ITEM.get(id.contains(":") ? ResourceLocation.parse(id) : BugsAndBiomes.id(id)).getDefaultInstance();
    }

    private void icon(GuiGraphics graphics, String id, int x, int y, int size) {
        stack(graphics, item(id), x, y, size);
    }

    private void stack(GuiGraphics graphics, ItemStack stack, int x, int y, int size) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(size / 16f, size / 16f, 1);
        graphics.renderItem(stack, 0, 0);
        graphics.pose().popPose();
    }

    private void frame(GuiGraphics graphics, int x, int y, int width, int height, boolean active, boolean hover) {
        graphics.fill(x, y, x + width, y + height, active ? 0xff18736c : hover ? 0xff975d20 : EDGE);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1,
                active ? 0xfff8cf7e : hover ? 0xffffefcc : 0xfff5e5c7);
    }

    private void button(GuiGraphics graphics, String name, int x, int y, int width, Runnable action) {
        frame(graphics, x, y, width, 15, false, control(x, y, width, 15, action));
        int offset = Math.max(3, (width - font.width(name)) / 2);
        fit(graphics, name, x + offset, y + 4, width - 5);
    }

    private void row(GuiGraphics graphics, String name, String icon, int x, int y, boolean active, Runnable action) {
        frame(graphics, x, y, 144, 18, active, control(x, y, 144, 18, action));
        if (icon != null) icon(graphics, icon, x + 2, y + 1, 16);
        int inset = icon == null ? 5 : 21;
        fit(graphics, name, x + inset, y + 5, 130 - inset);
        label(graphics, ">", x + 134, y + 5);
    }

    private void pager(GuiGraphics graphics, int centre, int y, int page, int pages, java.util.function.IntConsumer set) {
        previous = () -> set.accept(Math.floorMod(page - 1, pages));
        next = () -> set.accept((page + 1) % pages);
        if (pages > 1) {
            button(graphics, "<", centre - 60, y, 18, previous);
            button(graphics, ">", centre + 42, y, 18, next);
        }
        heading(graphics, "Page " + (page + 1) + " / " + pages, centre, y + 3, 78);
    }

    private void tab(int target) {
        book.tab = target;
        book.selected = "";
        book.biomeIndex = book.fromBiome = book.building = false;
        menu = -1;
    }

    private void chapter(GuideChapter choice) {
        tab(4);
        book.chapter = choice;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderBackground(graphics, mouseX, mouseY, delta);
        controls.clear();
        previous = next = null;
        activeSearch = null;
        tooltip = null;
        statusTooltip = null;
        pointerX = (int) ((mouseX - left) / scale);
        pointerY = (int) ((mouseY - top) / scale);
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 0);
        graphics.pose().scale(scale, scale, 1);
        for (int index = 0; index < TABS.length; index++) {
            int target = index;
            int x = 16 + index * 66;
            int y = book.tab == index ? 0 : 4;
            boolean hover = control(x, y, 64, 21 - y, () -> tab(target));
            graphics.fill(x, y + 2, x + 64, 22, 0xff251b12);
            graphics.fill(x + 1, y, x + 63, 22, 0xff000000 | COLOURS[index]);
            graphics.fill(x + 3, y + 1, x + 61, y + 2, 0x66ffffff);
            icon(graphics, ICONS[index], x + 2, y + 2, 14);
            graphics.drawCenteredString(font, TABS[index], x + 39, y + 5, hover ? 0xffdd75 : 0xfff2cf);
        }
        graphics.blit(PAPER, 0, 0, 0, 0, 360, 252, 360, 252);
        switch (book.tab) {
            case 0 -> journal(graphics);
            case 1 -> {
                if (book.biomeIndex) biomeIndex(graphics);
                else if (!book.selected.isEmpty()) details(graphics, species.stream()
                        .filter(bug -> bug.path.equals(book.selected)).findFirst().orElseThrow());
                else catalog(graphics, delta);
            }
            case 2 -> research(graphics);
            case 3 -> crafting(graphics, delta);
            case 4 -> {
                if (book.building) structures(graphics);
                else handbook(graphics);
            }
        }
        graphics.pose().popPose();
        if (statusTooltip != null) graphics.renderComponentTooltip(font, statusTooltip, mouseX, mouseY);
        else if (tooltip != null) graphics.renderTooltip(font, tooltip, mouseX, mouseY);
    }

    private void level(GuiGraphics graphics, int y) {
        int points = Research.points(journal);
        int level = Research.level(points);
        heading(graphics, "Research Level " + level, 96, y, 135);
        int filled = level == Research.MAX_LEVEL ? 8 : points % Research.FINDINGS_PER_LEVEL;
        for (int i = 0; i < 8; i++) {
            int x = 36 + i * 15;
            graphics.fill(x, y + 15, x + 15, y + 23, 0xff674323);
            graphics.fill(x + 1, y + 16, x + 15, y + 22, i < filled ? 0xff69ad35 : 0xffefd9b5);
        }
        String goal = level == Research.MAX_LEVEL ? "Maximum level" : (8 - filled) + " to level " + (level + 1);
        fit(graphics, points + " findings  ·  " + goal, 35, y + 28, 128);
    }

    private void journal(GuiGraphics graphics) {
        icon(graphics, "rainbow_stag_beetle", 63, 32, 66);
        icon(graphics, "minecraft:fern", 39, 68, 23);
        icon(graphics, "minecraft:fern", 130, 68, 23);
        heading(graphics, "Bugs & Biomes", 96, 98, 143);
        fit(graphics, "Entomologist's Field Guide", 31, 112, 133);
        level(graphics, 128);
        String[] labels = {"Discovered", "Examined", "Dissected"};
        String[] icons = {"copper_magnifying_glass", "minecraft:book", "copper_scalpel"};
        String[] totals = {progress(-1), "" + species.stream().filter(bug -> journal.getInt(bug.path) == Research.COMPLETE).count(),
                "" + species.stream().filter(bug -> Dissection.findings(journal, bug.path) == Dissection.DONE).count()};
        for (int i = 0; i < 3; i++) {
            int y = 169 + i * 17;
            icon(graphics, icons[i], 31, y, 14);
            label(graphics, labels[i], 49, y + 3);
            label(graphics, totals[i], 161 - font.width(totals[i]), y + 3);
        }
        title(graphics, "Contents", 264, 35);
        row(graphics, "Species Index", "blue_morpho", 192, 55, false, () -> tab(1));
        row(graphics, "Biome Index", "minecraft:grass_block", 192, 76, false, this::openIndex);
        row(graphics, "Research", ICONS[2], 192, 97, false, () -> tab(2));
        row(graphics, BREED.title, BREED.recipe, 192, 118, false, () -> chapter(BREED));
        row(graphics, ARMOUR.title, "field_chestplate", 192, 139, false, () -> chapter(ARMOUR));
        row(graphics, BUILD.title, "uv_lamp", 192, 160, false, () -> chapter(BUILD));
        row(graphics, EXHIBIT.title, EXHIBIT.recipe, 192, 181, false, () -> chapter(EXHIBIT));
        row(graphics, TRADE.title, "minecraft:emerald", 192, 202, false, () -> chapter(TRADE));
    }

    private void research(GuiGraphics graphics) {
        title(graphics, "Research", 96, 35);
        icon(graphics, ICONS[2], 68, 50, 55);
        icon(graphics, "minecraft:writable_book", 113, 76, 24);
        level(graphics, 107);
        title(graphics, "Examination modes", 96, 149);
        String[] modes = {"Manual", "Assisted", "Automatic"};
        int level = Research.level(Research.points(journal));
        for (int i = 0; i < modes.length; i++) {
            int required = Research.REQUIRED_LEVEL[i];
            int y = 168 + i * 18;
            frame(graphics, 29, y, 135, 16, false, false);
            boolean unlocked = level >= required;
            graphics.drawString(font, unlocked ? "✓" : "-", 33, y + 4, unlocked ? 0x317527 : INK, false);
            label(graphics, modes[i], 45, y + 4);
            label(graphics, "Level " + required, 119, y + 4);
        }
        title(graphics, "Fieldwork", 264, 35);
        String[] names = {"Observe", "Examine", "Dissect"};
        String[] advice = {"Watch a bug for 1.5 seconds with a spyglass or goggles.",
                "Catch a bug and match tools to body parts at the Examination Table.",
                "Fully examine a species first. Dissect it to discover materials."};
        GuideChapter[] chapters = {CATCH, STUDY, DISSECT};
        for (int i = 0; i < 3; i++) {
            int y = 54 + i * 49;
            GuideChapter choice = chapters[i];
            if (control(192, y, 144, 48, () -> chapter(choice))) tooltip = Component.literal("Read " + choice.title);
            icon(graphics, i == 0 ? "minecraft:spyglass" : choice.recipe, 193, y + 6, 33);
            heading(graphics, names[i], 258, y, 61);
            paragraph(graphics, advice[i], 230, y + 13, 104, 34);
        }
        button(graphics, "View unfinished research >", 193, 205, 141, () -> {
            tab(1);
            resetFilters();
            book.filter = 3;
        });
    }

    private void resetFilters() {
        book.filterRealm = null;
        book.biome = "";
        book.group = book.rarity = book.filter = book.page = 0;
        book.savedOnly = false;
        search.setValue("");
    }

    private boolean matches(Species bug) {
        if (book.group > 0 && book.group != bug.group + 1) return false;
        if (book.savedOnly && (!bug.known || !saved(bug))) return false;
        if (book.filterRealm != null && bug.realm() != book.filterRealm) return false;
        if (!book.biome.isEmpty() && !bug.habitats().contains(book.biome)) return false;
        if (book.rarity > 0 && SpeciesProfile.ALL.get(bug.path).tier() != book.rarity) return false;
        int flags = journal.getInt(bug.path);
        boolean done = Dissection.findings(journal, bug.path) == Dissection.DONE;
        boolean include = switch (book.filter) {
            case 1 -> bug.known;
            case 2 -> !bug.known;
            case 3 -> bug.known && (flags != Research.COMPLETE || !done);
            case 4 -> (flags & Research.OBSERVED) == 0;
            case 5 -> (flags & Research.OBSERVED) != 0 && flags != Research.COMPLETE;
            case 6 -> flags == Research.COMPLETE && !done;
            case 7 -> flags == Research.COMPLETE && done;
            default -> true;
        };
        String query = book.query.strip().toLowerCase(Locale.ROOT);
        return include && (query.isEmpty() || bug.known && (bug.name() + " " + bug.info("taxon") + " "
                + bug.info("habitat")).toLowerCase(Locale.ROOT).contains(query));
    }

    private void choices(GuiGraphics graphics, String title, List<String> options, int selected,
                         java.util.function.IntConsumer setter) {
        title(graphics, title, 96, 35);
        for (int i = menuPage * 8; i < Math.min(options.size(), menuPage * 8 + 8); i++) {
            int value = i;
            button(graphics, (selected == i ? "> " : "") + options.get(i), 24, 53 + i % 8 * 17, 144,
                    () -> { setter.accept(value); menu = -1; });
        }
        pager(graphics, 96, 189, menuPage, (options.size() + 7) / 8, value -> menuPage = value);
        button(graphics, "Cancel", 52, 206, 88, () -> menu = -1);
    }

    private void catalog(GuiGraphics graphics, float delta) {
        var visible = species.stream().filter(this::matches).toList();
        int pages = Math.max(1, Math.ceilDiv(visible.size(), PAGE_SIZE));
        book.page = Math.min(book.page, pages - 1);
        title(graphics, book.group == 0 ? "All species" : GROUPS[book.group - 1], 264, 35);
        String caption = visible.isEmpty() ? "No matches" : "";
        for (int i = 0; i < PAGE_SIZE && book.page * PAGE_SIZE + i < visible.size(); i++) {
            Species bug = visible.get(book.page * PAGE_SIZE + i);
            int x = 195 + i % 4 * 35, y = 53 + i / 4 * 34;
            boolean hover = control(x, y, 33, 33, () -> {
                book.selected = bug.path;
                rotation = 0;
                menu = -1;
            });
            frame(graphics, x, y, 33, 33, hover, false);
            if (bug.known) {
                graphics.blit(bug.texture(), x + 3, y + 3, 0, 0, 27, 27, 27, 27);
                int flags = journal.getInt(bug.path);
                int findings = Dissection.findings(journal, bug.path);
                if (saved(bug)) ribbon(graphics, x + 3, y);
                if (flags == Research.COMPLETE && findings == Dissection.DONE)
                    graphics.drawString(font, "✓", x + 24, y + 23, 0x26812c, false);
                if (hover) statusTooltip = List.of(Component.literal(bug.name()), SpeciesProfile.ALL.get(bug.path).rarityTooltip(),
                        Component.literal((flags & Research.OBSERVED) != 0 ? "Observed" : "Observation needed"),
                        Component.literal("Examination " + Integer.bitCount(flags & 15) + "/4"),
                        Component.literal("Dissection " + Integer.bitCount(findings) + "/4"));
            } else silhouette(graphics, bug, x + 1, y + 1);
            if (hover) caption = bug.known ? bug.name() : "Undiscovered";
        }
        if (!caption.isEmpty()) heading(graphics, caption, 264, 191, 142);
        pager(graphics, 264, 205, book.page, pages, value -> book.page = value);
        List<String> groups = new ArrayList<>(List.of("All groups"));
        groups.addAll(SpeciesProfile.GROUPS);
        if (menu == 1) {
            biomeList(graphics, true);
            return;
        }
        String biomeLabel = book.filterRealm == null ? "All biomes"
                : book.biome.isEmpty() ? book.filterRealm.title : book.biome;
        var rarities = List.of("All rarities", "Common", "Uncommon", "Rare", "Epic", "Legendary");
        var options = List.of(groups, List.of(biomeLabel), rarities, FILTERS);
        int[] current = {book.group, 0, book.rarity, book.filter};
        if (menu >= 0) {
            choices(graphics, options.get(menu).getFirst(), options.get(menu), current[menu], value -> {
                switch (menu) {
                    case 0 -> book.group = value;
                    case 2 -> book.rarity = value;
                    case 3 -> book.filter = value;
                }
                book.page = 0;
            });
            return;
        }
        title(graphics, "Species Index", 96, 35);
        var grouped = species.stream().filter(bug -> book.group == 0 || bug.group == book.group - 1).toList();
        long discovered = grouped.stream().filter(Species::known).count();
        graphics.fill(25, 54, 76, 62, 0xff674323);
        graphics.fill(26, 55, 75, 61, 0xffefd9b5);
        graphics.fill(26, 55, 26 + (int) (49 * discovered / grouped.size()), 61, 0xff69ad35);
        fit(graphics, discovered + "/" + grouped.size() + " discovered", 80, 54, 87);
        searchField(graphics, search, delta);
        String[] icons = {ICONS[1], "minecraft:grass_block", "minecraft:nether_star", ICONS[2]};
        for (int i = 0; i < 4; i++) {
            int index = i;
            row(graphics, options.get(i).get(current[i]), icons[i], 24, 92 + i * 22, i == 1 ? book.filterRealm != null : current[i] > 0,
                    () -> {
                        menu = index;
                        if (index == 1) {
                            menuRealm = book.filterRealm == null ? Realm.OVERWORLD : book.filterRealm;
                            menuPage = Math.max(0, habitats.get(menuRealm).indexOf(book.biome)) / BIOMES_PER_PAGE;
                        } else menuPage = current[index] / 8;
                    });
        }
        button(graphics, (book.savedOnly ? "[x]" : "[ ]") + " Bookmarked only", 31, 183, 130,
                () -> { book.savedOnly = !book.savedOnly; book.page = 0; });
        button(graphics, "Reset filters", 42, 205, 108, this::resetFilters);
    }

    private void ribbon(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 8, y + 10, 0xffac3029);
        for (int i = 0; i < 4; i++) {
            graphics.fill(x + i, y + 10, x + i + 1, y + 14 - i, 0xffac3029);
            graphics.fill(x + 7 - i, y + 10, x + 8 - i, y + 14 - i, 0xffac3029);
        }
    }

    private String progress(int category) {
        var groupEntries = species.stream().filter(bug -> category < 0 || bug.group == category).toList();
        return groupEntries.stream().filter(Species::known).count() + "/" + groupEntries.size();
    }

    private void silhouette(GuiGraphics graphics, Species bug, int x, int y) {
        if (bug != null) {
            graphics.setColor(0,0,0,.56f);
            graphics.blit(bug.texture(),x,y,0,0,30,30,30,30);
            graphics.setColor(1,1,1,1);
        } else {
            graphics.fill(x+5,y+5,x+25,y+25,0xff866247);
        }
        graphics.drawCenteredString(font, "?", x + 15, y + 11, 0xfff4d9);
    }

    private void biomeIcon(GuiGraphics graphics, String biome, int x, int y) {
        var item = switch (biome) {
            case "Jungle" -> Items.JUNGLE_SAPLING;
            case "Bamboo Jungle" -> Items.BAMBOO;
            case "Sparse Jungle" -> Items.COCOA_BEANS;
            case "Mangrove Swamp" -> Items.MANGROVE_PROPAGULE;
            case "Plains" -> Items.WHEAT;
            case "Sunflower Plains" -> Items.SUNFLOWER;
            case "Flower Forest" -> Items.PEONY;
            case "Forest" -> Items.OAK_SAPLING;
            case "Dark Forest" -> Items.DARK_OAK_SAPLING;
            case "Savanna" -> Items.ACACIA_SAPLING;
            case "Savanna Plateau" -> Items.ACACIA_LOG;
            case "Meadow" -> Items.CORNFLOWER;
            case "River" -> Items.WATER_BUCKET;
            case "Windswept Hills" -> Items.EMERALD_ORE;
            case "Crimson Forest" -> Items.CRIMSON_FUNGUS;
            case "Warped Forest" -> Items.WARPED_FUNGUS;
            case "Nether Wastes" -> Items.NETHERRACK;
            case "Basalt Deltas" -> Items.BASALT;
            case "Soul Sand Valley" -> Items.SOUL_SAND;
            case "End Highlands" -> Items.CHORUS_FLOWER;
            case "End Midlands" -> Items.CHORUS_FRUIT;
            case "The End", "End Barrens", "Small End Islands" -> Items.END_STONE;
            case "Desert", "Beach" -> Items.SAND;
            case "Badlands" -> Items.RED_SAND;
            case "Stony Shore", "Stony Peaks" -> Items.STONE;
            case "Cherry Grove" -> Items.CHERRY_SAPLING;
            case "Lush Caves" -> Items.GLOW_BERRIES;
            case "Dripstone Caves" -> Items.POINTED_DRIPSTONE;
            case "Swamp" -> Items.LILY_PAD;
            case "Birch Forest", "Old Growth Birch Forest" -> Items.BIRCH_SAPLING;
            case "Taiga", "Old Growth Spruce Taiga", "Snowy Taiga" -> Items.SPRUCE_SAPLING;
            case "Windswept Savanna" -> Items.ACACIA_SAPLING;
            default -> Items.GRASS_BLOCK;
        };
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(.75f, .75f, 1);
        graphics.renderItem(item.getDefaultInstance(), 0, 0);
        graphics.pose().popPose();
    }

    private void backToIndex() {
        book.selected = "";
        book.biomeIndex = book.fromBiome;
        book.fromBiome = false;
    }

    private void portrait(GuiGraphics graphics, SpeciesProfile profile) {
        if (!(item(profile.id()).getItem() instanceof BugItem bug)) return;
        if (display == null) display = new DomeDisplay(minecraft.getEntityModels()::bakeLayer);
        graphics.flush();
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(96, 98, 90);
        float size = !profile.original() ? 55 : profile.broadWings() ? 76 : profile.id().equals("ladybug") ? 65 : 48;
        pose.scale(size, size, size);
        pose.mulPose(Axis.XP.rotationDegrees(-74));
        pose.mulPose(Axis.YP.rotationDegrees(rotation));
        pose.translate(0, -21f / 16, 0);
        Lighting.setupForEntityInInventory();
        display.examine(bug, pose, graphics.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        graphics.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
    }

    private void fact(GuiGraphics graphics, int y, ItemStack icon, String name, String value) {
        frame(graphics, 192, y, 144, 14, false, false);
        stack(graphics, icon, 194, y + 1, 12);
        fit(graphics, name, 208, y + 3, 46);
        fit(graphics, value, 257, y + 3, 76);
    }

    private void details(GuiGraphics graphics, Species bug) {
        button(graphics, book.fromBiome ? "< Biome Index" : "< Species Index", 38, 206, 116, this::backToIndex);
        if (!bug.known) {
            title(graphics, "Undiscovered", 96, 36);
            silhouette(graphics, bug, 81, 90);
            heading(graphics, GROUPS[bug.group], 96, 135, 130);
            title(graphics, "First sighting", 264, 36);
            paragraph(graphics, CATCH.intro, 196, 72, 139, 85);
            button(graphics, "Catching bugs >", 199, 184, 130, () -> chapter(CATCH));
            return;
        }
        var profile = SpeciesProfile.ALL.get(bug.path);
        heading(graphics, bug.name(), 100, 36, 121);
        heading(graphics, bug.info("taxon"), 96, 50, 137);
        if (saved(bug)) ribbon(graphics, 25, 28);
        else graphics.renderOutline(25, 29, 8, 13, 0xff794320);
        if (control(22, 27, 14, 18, () -> toggleBookmark(bug)))
            tooltip = Component.literal(saved(bug) ? "Remove bookmark" : "Bookmark species");
        portrait(graphics, profile);
        previous = () -> rotation -= 30;
        next = () -> rotation += 30;
        button(graphics, "<", 25, 96, 16, previous);
        button(graphics, ">", 151, 96, 16, next);
        heading(graphics, profile.rarityTooltip().getString(), 96, 135, 130);
        title(graphics, "Field notes", 96, 149);
        paragraph(graphics, bug.info("note"), 25, 167, 142, 37);

        title(graphics, "In the wild", 264, 34);
        biomeIcon(graphics, bug.habitats().getFirst(), 193, 50);
        fit(graphics, bug.info("habitat"), 209, 52, 125);
        if (control(192, 49, 144, 13, () -> showBiome(bug.realm(), bug.habitats().getFirst())))
            tooltip = Component.literal(bug.info("habitat"));
        String condition = switch (profile.habitat()) {
            case "wood" -> "Near logs or podzol";
            case "water" -> "Near water";
            case "foliage" -> "Near leaves, bamboo or flowers";
            case "canopy" -> "On canopy leaves in the morning";
            case "clear" -> "Clear weather";
            default -> profile.aquatic() ? "On water" : "Open habitat";
        };
        String activity = switch (profile.activity()) {
            case "light" -> profile.dimension().equals("overworld") ? "Daylight" :
                    profile.dimension().equals("the_end") ? "Exposed or bright" : "Bright";
            case "dark" -> profile.dimension().equals("overworld") ? "Night or darkness" : "Low light";
            default -> "Any light";
        };
        icon(graphics, "minecraft:clock", 193, 63, 12);
        fit(graphics, activity + " · " + condition, 209, 65, 125);
        if (pointerX >= 192 && pointerX < 336 && pointerY >= 63 && pointerY < 76)
            statusTooltip = List.of(Component.literal(activity), Component.literal(condition));
        var attractions = Arrays.stream(Habitat.values()).filter(kind -> kind.attracts(profile)).toList();
        if (!attractions.isEmpty()) {
            var kind = attractions.getFirst();
            stack(graphics, kind.block('*').asItem().getDefaultInstance(), 193, 76, 12);
            fit(graphics, kind.title + (kind == Habitat.SHEET ? " at night" : ""), 209, 78, 125);
            if (control(192, 76, 144, 12, () -> build(kind)))
                statusTooltip = attractions.stream().<Component>map(entry -> Component.literal(entry.title)).toList();
        }
        int flags = journal.getInt(bug.path);
        int internal = Dissection.findings(journal, bug.path);
        boolean examined = flags == Research.COMPLETE, dissected = internal == Dissection.DONE;
        var rule = Breeding.of(profile);
        title(graphics, "Breeding", 264, 91);
        if (control(192, 90, 144, 16, () -> chapter(BREED))) tooltip = Component.literal("Open breeding guide");
        ItemStack locked = Items.PAPER.getDefaultInstance();
        fact(graphics, 107, examined ? (rule.food() == null ? Items.OAK_LEAVES : rule.food()).getDefaultInstance() : locked,
                "Food", examined ? rule.foodName() : "Examine first");
        fact(graphics, 122, dissected ? rule.preferredBlock().asItem().getDefaultInstance() : locked,
                "Best base", dissected ? rule.preferredBlock().getName().getString() + " (2×)" : "Dissect first");
        fact(graphics, 137, Items.CLOCK.getDefaultInstance(), "Base time",
                examined ? Breeding.duration(profile) / 1200 + " minutes" : "Examine first");
        title(graphics, "Research", 264, 154);
        String movement = (flags & Research.OBSERVED) == 0 ? "Unobserved" : profile.flies() ? "Flight" : profile.aquatic() ? "Water" : "Ground";
        if (control(192, 153, 144, 15, () -> tab(2))) tooltip = Component.literal("Observation: " + movement);
        for (int i = 0; i < 2; i++) {
            int y = 170 + 15 * i;
            int fields = i == 0 ? flags & 15 : internal;
            fit(graphics, i == 0 ? "Examined" : "Dissected", 195, y + 2, 58);
            for (int field = 0; field < 4; field++) {
                int x = 255 + field * 12;
                boolean found = (fields & 1 << field) != 0;
                graphics.fill(x, y + 1, x + 9, y + 10, found ? 0xff598433 : EDGE);
                if (pointerX >= x && pointerX < x + 11 && pointerY >= y && pointerY < y + 12)
                    tooltip = Component.literal(found ? profile.field(field, i == 1) : "Unknown");
            }
            label(graphics, Integer.bitCount(fields) + "/4", 309, y + 2);
        }
        if (!examined) button(graphics, "Examine to reveal drops", 196, 204, 135, () -> chapter(STUDY));
        else {
            int count = Dissection.outputs(bug.path);
            int width = 144 / count;
            for (int i = 0; i < count; i++) {
                int x = 192 + i * width;
                var drop = Dissection.reward(bug.path, i);
                stack(graphics, drop, x, 203, 15);
                fit(graphics, drop.getHoverName().getString(), x + 16, 207, width - 18);
                if (control(x, 203, width, 16, () -> chapter(DISSECT)))
                    tooltip = i == 2 ? Component.literal(drop.getHoverName().getString() + " (25%)") : drop.getHoverName();
            }
        }
    }

    private void openIndex() {
        showBiome(book.indexRealm, habitats.get(book.indexRealm).getFirst());
    }

    private void showBiome(Realm realm, String name) {
        tab(1);
        book.biomeIndex = true;
        book.indexRealm = realm;
        book.habitat = name;
        book.indexPage = Math.max(0, habitats.get(realm).indexOf(name)) / BIOMES_PER_PAGE;
        book.habitatPage = 0;
    }

    private void filterBiome(Realm realm, String name) {
        book.filterRealm = realm;
        book.biome = name;
        book.page = 0;
        menu = -1;
    }

    private void biomeList(GuiGraphics graphics, boolean filtering) {
        Realm realm = filtering ? menuRealm : book.indexRealm;
        List<String> names = habitats.get(realm);
        int page = filtering ? menuPage : book.indexPage;
        title(graphics, filtering ? "Choose biome" : "Biome Index", 96, 34);
        int x = 24;
        for (Realm choice : Realm.values()) {
            int width = choice == Realm.OVERWORLD ? 60 : choice == Realm.NETHER ? 46 : 34;
            boolean hover = control(x, 52, width, 15, () -> {
                if (filtering) {
                    menuRealm = choice;
                    menuPage = 0;
                } else showBiome(choice, habitats.get(choice).getFirst());
            });
            frame(graphics, x, 52, width, 15, choice == realm, hover);
            fit(graphics, choice.title, x + Math.max(3, (width - font.width(choice.title)) / 2), 56, width - 6);
            x += width + 2;
        }
        if (filtering) {
            button(graphics, "All biomes", 24, 70, 67, () -> filterBiome(null, ""));
            button(graphics, "All " + realm.title, 93, 70, 75, () -> filterBiome(realm, ""));
        }
        int start = page * BIOMES_PER_PAGE;
        for (int row = 0; row < BIOMES_PER_PAGE && start + row < names.size(); row++) {
            String biome = names.get(start + row);
            int y = (filtering ? 88 : 74) + row * (filtering ? 16 : 18);
            boolean active = filtering ? realm == book.filterRealm && book.biome.equals(biome) : book.habitat.equals(biome);
            frame(graphics, 24, y, 144, 15, active, control(24, y, 144, 15, () -> {
                if (filtering) filterBiome(realm, biome);
                else showBiome(realm, biome);
            }));
            fit(graphics, biome, 44, y + 4, 120);
            biomeIcon(graphics, biome, 28, y + 1);
        }
        pager(graphics, 96, 185, page, Math.ceilDiv(names.size(), BIOMES_PER_PAGE), value -> {
            if (filtering) menuPage = value;
            else showBiome(realm, names.get(value * BIOMES_PER_PAGE));
        });
        if (filtering) button(graphics, "Cancel", 52, 205, 88, () -> menu = -1);
        else button(graphics, "Back", 52, 205, 88, () -> tab(0));
    }

    private void biomeIndex(GuiGraphics graphics) {
        biomeList(graphics, false);
        biomeIcon(graphics, book.habitat, 199, 38);
        heading(graphics, book.habitat, 271, 39, 112);
        var residents = species.stream().filter(bug -> bug.realm() == book.indexRealm && bug.habitats().contains(book.habitat)).toList();
        int pages = (residents.size() + 6) / 7;
        if (pages > 1) {
            button(graphics,"<",201,202,23,() -> book.habitatPage = Math.floorMod(book.habitatPage-1,pages));
            label(graphics,(book.habitatPage+1)+"/"+pages,254,206);
            button(graphics,">",306,202,23,() -> book.habitatPage = (book.habitatPage+1)%pages);
        }
        int y = 60;
        for (Species bug : residents.stream().skip(book.habitatPage * 7L).limit(7).toList()) {
            if (bug.known()) {
                button(graphics, bug.name(), 194, y, 145, () -> {
                    book.selected = bug.path;
                    book.biomeIndex = false;
                    book.fromBiome = true;
                    rotation = 0;
                });
            } else {
                label(graphics, "?   " + GROUPS[bug.group], 201, y + 4);
            }
            y += 20;
        }
    }

    private void openRecipe(String id) {
        tab(3);
        recipeSearch.setValue("");
        book.recipe = id;
        book.category = 0;
        book.recipePage = 0;
        for (int i = 0; i < recipes.size(); i++) {
            if (recipes.get(i).id().equals(id)) {
                book.recipePage = i / 6;
                return;
            }
        }
        recipeSearch.setValue(id.replace('_', ' '));
    }

    private void crafting(GuiGraphics graphics, float delta) {
        String query = book.recipeQuery.strip().toLowerCase(Locale.ROOT);
        var visible = recipes.stream().filter(entry -> book.category == 0 || entry.category() == book.category)
                .filter(entry -> entry.name().toLowerCase(Locale.ROOT).contains(query)).toList();
        int pages = Math.max(1, (visible.size() + 5) / 6);
        book.recipePage = Math.min(book.recipePage, pages - 1);
        int start = book.recipePage * 6;
        var rows = visible.subList(start, Math.min(start + 6, visible.size()));
        var selected = rows.stream().filter(entry -> entry.id().equals(book.recipe)).findFirst()
                .orElse(rows.isEmpty() ? null : rows.getFirst());
        if (menu >= 0) {
            choices(graphics, "Recipe category", GuideRecipe.CATEGORIES, book.category, value -> {
                book.category = value;
                book.recipePage = 0;
            });
        } else {
            title(graphics, "Crafting", 96, 33);
            searchField(graphics, recipeSearch, delta);
            button(graphics, GuideRecipe.CATEGORIES.get(book.category) + "  v", 24, 69, 144, () -> {
                menu = 0;
                menuPage = 0;
            });
            int y = 86;
            for (var entry : rows) {
                boolean hover = control(24, y, 144, 18, () -> book.recipe = entry.id());
                frame(graphics, 24, y, 144, 18, selected == entry, hover);
                stack(graphics, entry.output(), 26, y + 1, 16);
                fit(graphics, entry.name(), 45, y + 5, 120);
                if (hover) tooltip = entry.output().getHoverName();
                y += 19;
            }
            pager(graphics, 96, 204, book.recipePage, pages, value -> book.recipePage = value);
        }
        if (selected == null) {
            title(graphics, "No recipes found", 264, 36);
            button(graphics, "Reset filters", 201, 125, 126, () -> {
                recipeSearch.setValue("");
                book.category = book.recipePage = 0;
            });
            return;
        }
        title(graphics, selected.name(), 264, 35);
        var gear = selected.gear();
        if (gear != null) {
            if (menu < 0) {
                // Keep the effect and cooldown available even before the recipe is unlocked.
                if (pointerX >= 192 && pointerX < 336 && pointerY >= 33 && pointerY < 50)
                    statusTooltip = List.of(Component.literal(gear.description), Component.literal("Cooldown: " + gear.cooldown / 20 + "s"));
            }
            if (Dissection.findings(journal, gear.species) != Dissection.DONE) {
                icon(graphics, gear.species, 244, 59, 40);
                paragraph(graphics, "Fully dissect the " + item(gear.species).getHoverName().getString()
                        + " to reveal this recipe.", 197, 106, 134, 40);
                paragraph(graphics, gear.description + " Cooldown: " + gear.cooldown / 20 + "s.", 197, 150, 134, 48);
                button(graphics, "Dissection guide >", 196, 204, 136, () -> chapter(DISSECT));
                return;
            }
        }
        recipeGrid(graphics, selected);
        button(graphics, selected.chapter().title + " >", 196, 205, 136, () -> chapter(selected.chapter()));
    }

    private void recipeGrid(GuiGraphics graphics, GuideRecipe entry) {
        var ingredients = entry.pattern().getIngredients();
        int columns = entry.pattern() instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        var counts = new java.util.LinkedHashMap<String, Integer>();
        var icons = new java.util.LinkedHashMap<String, ItemStack>();
        for (int index = 0; index < 9; index++) {
            int column = index % 3;
            int x = 200 + column * 22, y = 54 + index / 3 * 22;
            frame(graphics, x, y, 21, 21, false, false);
            int slot = index / 3 * columns + column;
            if (column >= columns || slot >= ingredients.size()) continue;
            Ingredient ingredient = ingredients.get(slot);
            var options = ingredient.getItems();
            if (options.length == 0) continue;
            ItemStack example = options[(int) (minecraft.level.getGameTime() / 30 % options.length)];
            drawStack(graphics, example, x + 2, y + 2);
            String name = options.length > 1 && Arrays.stream(options).allMatch(option -> option.is(net.minecraft.tags.ItemTags.PLANKS))
                    ? "Any planks" : example.getHoverName().getString();
            counts.merge(name, 1, Integer::sum);
            icons.put(name, example);
        }
        heading(graphics, "->", 277, 81, 17);
        stack(graphics, entry.output(), 290, 65, 39);
        if (entry.output().getCount() > 1) label(graphics, "×" + entry.output().getCount(), 309, 106);
        title(graphics, entry.pattern() instanceof ShapedRecipe ? "Materials" : "Any arrangement", 264, 123);
        int step = Math.min(15, 62 / Math.max(1, counts.size()));
        int y = 140;
        for (var material : counts.entrySet()) {
            stack(graphics, icons.get(material.getKey()), 197, y, step);
            fit(graphics, material.getKey(), 215, y + (step - 8) / 2, 100);
            label(graphics, material.getValue().toString(), 322, y + (step - 8) / 2);
            y += step;
        }
        if (entry.gear() != null && pointerX >= 286 && pointerX < 336 && pointerY >= 60 && pointerY < 118) {
            var gear = entry.gear();
            statusTooltip = List.of(Component.literal(gear.description), Component.literal("Cooldown: " + gear.cooldown / 20 + "s"),
                    Component.literal("25% chance of " + gear.component().getHoverName().getString() + " from "
                            + item(gear.species).getHoverName().getString()));
        }
    }

    private void drawStack(GuiGraphics graphics, ItemStack stack, int x, int y) {
        graphics.renderItem(stack, x, y);
        if (pointerX >= x && pointerX < x + 16 && pointerY >= y && pointerY < y + 16) tooltip = stack.getHoverName();
    }

    private void handbook(GuiGraphics graphics) {
        title(graphics, "Handbook", 96, 34);
        int y = 51;
        for (var chapter : GuideChapter.values()) {
            row(graphics, chapter.title, chapter == TRADE ? "minecraft:emerald" : chapter.recipe,
                    24, y, book.chapter == chapter, () -> chapter(chapter));
            y += 19;
        }
        var choice = book.chapter;
        title(graphics, choice.title, 264, 34);
        if (choice == BUILD) {
            if (menu == 1) {
                paragraph(graphics, BUILD.intro, 195, 53, 137, 60);
                paragraph(graphics, BUILD.advice, 195, 118, 137, 57);
                button(graphics, "Hammer recipe", 194, 182, 140, () -> openRecipe(BUILD.recipe));
                button(graphics, "< Structures", 194, 201, 140, () -> menu = -1);
                return;
            }
            int row = 52;
            for (var kind : Habitat.values()) {
                var target = kind.block('*').asItem().getDefaultInstance();
                button(graphics, kind.title, 212, row, 124, () -> build(kind));
                stack(graphics, target, 193, row, 15);
                row += 18;
            }
            button(graphics, "Building tips", 194, 181, 140, () -> { menu = 1; });
            button(graphics, "UV Lamp recipe", 194, 201, 140, () -> openRecipe("uv_lamp"));
            return;
        }
        icon(graphics, choice == TRADE ? "minecraft:emerald" : choice.recipe, 249, 50, 30);
        paragraph(graphics, choice.intro, 194, 83, 140, 50);
        paragraph(graphics, choice.advice, 194, 137, 140, 48);
        button(graphics, "Crafting recipe", 194, 187, 140, () -> openRecipe(choice.recipe));
        switch (choice) {
            case START -> button(graphics, "Biome Index", 194, 205, 140, this::openIndex);
            case STUDY, DISSECT -> button(graphics, "Research", 194, 205, 140, () -> tab(2));
            case ARMOUR -> button(graphics, "Insect gear", 194, 205, 140, () -> {
                tab(3);
                recipeSearch.setValue("");
                book.category = 4;
                book.recipePage = 0;
            });
            case CATCH -> button(graphics, "Bug Dome recipe", 194, 205, 140, () -> openRecipe("dome"));
            case EXHIBIT -> button(graphics, "Insect Mesh recipe", 194, 205, 140, () -> openRecipe("insect_mesh"));
            default -> button(graphics, "Species Index", 194, 205, 140, () -> tab(1));
        }
    }

    private void build(Habitat structure) {
        chapter(BUILD);
        book.structure = structure;
        book.building = true;
        book.layer = -1;
        book.angle = 0;
    }

    private void structures(GuiGraphics graphics) {
        var structure = book.structure;
        title(graphics, structure.title, 96, 34);
        title(graphics, "Activation", 264, 34);
        HabitatRenderer.preview(graphics, structure, book.layer, book.angle, 96, 86);
        HabitatRenderer.preview(graphics, structure, -2, book.angle, 264, 111);
        previous = () -> book.layer = Math.floorMod(book.layer, structure.height + 1) - 1;
        next = () -> book.layer = (book.layer + 2) % (structure.height + 1) - 1;
        button(graphics, "<", 24, 124, 16, previous);
        fit(graphics, book.layer < 0 ? "All layers" : "Layer " + (book.layer + 1), 45, 128, 54);
        button(graphics, ">", 100, 124, 16, next);
        button(graphics, "Turn", 121, 124, 46, () -> book.angle = (book.angle + 1) % 4);
        title(graphics, "Materials", 96, 142);
        var amounts = new java.util.LinkedHashMap<Character, Integer>();
        for (var cell : structure.cells) if (cell.code() != '.') amounts.merge(cell.code(), 1, Integer::sum);
        int step = Math.min(13, 65 / amounts.size());
        int y = 158;
        for (var entry : amounts.entrySet()) {
            char code = entry.getKey();
            var block = structure.block(code);
            ItemStack stack = switch (code) {
                case '~' -> Items.WATER_BUCKET.getDefaultInstance();
                case 'r' -> Items.POPPY.getDefaultInstance();
                case 'y' -> Items.DANDELION.getDefaultInstance();
                default -> block.asItem().getDefaultInstance();
            };
            stack(graphics, stack, 31, y, step);
            String name = code == '~' ? "Water source" : block.getName().getString();
            fit(graphics, name, 48, y + (step - 8) / 2, 97);
            label(graphics, entry.getValue().toString(), 150, y + (step - 8) / 2);
            y += step;
        }
        icon(graphics, BUILD.recipe, 194, 51, 18);
        String target = structure == Habitat.FEEDER ? "empty barrel" : structure.block('*').getName().getString();
        paragraph(graphics, "Use the hammer on the " + target + ".", 215, 51, 119, 21);
        if (control(192, 49, 144, 24, () -> openRecipe(BUILD.recipe)))
            tooltip = Component.literal("Open hammer recipe. Sneak and use the hammer to restore the blocks.");
        paragraph(graphics, structure.audience + " in suitable biomes.", 193, 151, 141, 19);
        stack(graphics, structure.booster.getDefaultInstance(), 193, 171, 14);
        fit(graphics, "Boost: " + structure.booster.getDescription().getString(), 210, 174, 124);
        if (pointerX >= 193 && pointerX < 334 && pointerY >= 171 && pointerY < 185)
            tooltip = Component.literal("50% more attraction attempts for 20 minutes.");
        button(graphics, HabitatRenderer.pinned() ? "Clear blueprint" : "Show blueprint", 193, 187, 141, this::blueprint);
        button(graphics, "< Attraction structures", 193, 205, 141, () -> chapter(BUILD));
    }

    private void blueprint() {
        var structure = book.structure;
        if (HabitatRenderer.pinned()) { HabitatRenderer.clear(); return; }
        var player=minecraft.player;
        if (!(player.pick(8,0,false) instanceof net.minecraft.world.phys.BlockHitResult hit)
                || hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK) {
            player.displayClientMessage(Component.literal("Look at the ground before opening the guide"),true);
            onClose();
            return;
        }
        var rotation=Hammer.facing(player).getRotated(net.minecraft.world.level.block.Rotation.values()[(4-book.angle)%4]);
        var base=hit.getBlockPos().above();
        var offset=structure.anchor.subtract(new net.minecraft.core.BlockPos(structure.width/2,0,structure.depth/2));
        HabitatRenderer.pin(structure,base.offset(offset.rotate(rotation)),rotation,false);
        player.displayClientMessage(Component.literal("Gold: hammer   Blue: missing   Red: clear   Green: correct"),true);
        onClose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        double x = (mouseX - left) / scale;
        double y = (mouseY - top) / scale;
        if (activeSearch != null) {
            boolean focus = x >= 24 && x < 168 && y >= activeSearch.getY() - 4 && y < activeSearch.getY() + 13;
            activeSearch.setFocused(focus);
            if (focus) {
                activeSearch.mouseClicked(x, y, button);
                return true;
            }
        }
        for (Control control : controls) {
            if (control.contains(x, y)) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
                control.action.run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (activeSearch != null && activeSearch.isFocused()) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) activeSearch.setFocused(false);
            else activeSearch.keyPressed(key, scanCode, modifiers);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && menu >= 0) {
            menu = -1;
            return true;
        }
        if (key == GLFW.GLFW_KEY_LEFT && previous != null) { previous.run(); return true; }
        if (key == GLFW.GLFW_KEY_RIGHT && next != null) { next.run(); return true; }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        return activeSearch != null && activeSearch.isFocused() && activeSearch.charTyped(character, modifiers);
    }
}
