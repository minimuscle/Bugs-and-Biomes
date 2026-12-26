package bugsandbiomes.client;

import bugsandbiomes.FieldGuide;
import net.minecraft.text.Text;
import vazkii.patchouli.api.PatchouliAPI;
import vazkii.patchouli.client.book.BookCategory;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.common.book.Book;
import vazkii.patchouli.common.book.BookRegistry;

public final class FieldGuideClient {
    public static final String UNKNOWN_BUG = "?";

    private FieldGuideClient() {
    }

    public static void register() {
        PatchouliAPI.get().registerFunction("bugsandbiomes_count", (scope, styles) -> progress(scope));
    }

    public static boolean isDiscovery(BookEntry entry) {
        return FieldGuide.ID.equals(entry.getBook().id)
                && entry.getId().getPath().startsWith(FieldGuide.DISCOVERIES);
    }

    public static boolean isCatalog(BookCategory category) {
        return FieldGuide.ID.equals(category.getBook().id)
                && category.getId().getPath().startsWith("catalog/");
    }

    private static String progress(String scope) {
        Book book = BookRegistry.INSTANCE.books.get(FieldGuide.ID);
        int caught = 0;
        int total = 0;
        if (book != null) {
            for (BookEntry entry : book.getContents().entries.values()) {
                if (isDiscovery(entry) && (scope.equals("all") || isInCategory(entry, scope))) {
                    total++;
                    if (!entry.isLocked()) {
                        caught++;
                    }
                }
            }
        }
        return Text.translatable("book.bugsandbiomes.caught", caught, total).getString();
    }

    private static boolean isInCategory(BookEntry entry, String scope) {
        for (BookCategory category = entry.getCategory(); category != null; category = category.getParentCategory()) {
            if (category.getId().getPath().equals(scope)) {
                return true;
            }
        }
        return false;
    }
}
