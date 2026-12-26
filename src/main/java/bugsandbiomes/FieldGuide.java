package bugsandbiomes;

import net.minecraft.advancement.Advancement;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class FieldGuide {
    public static final Identifier ID = BugsAndBiomes.id("entomologist_field_guide");
    public static final String DISCOVERIES = "discoveries/";

    private FieldGuide() {
    }

    public static void recordCatch(ServerPlayerEntity player, Identifier bugId) {
        Advancement discovery = player.getServerWorld().getServer().getAdvancementLoader()
                .get(new Identifier(bugId.getNamespace(), DISCOVERIES + bugId.getPath()));
        if (discovery != null) {
            player.getAdvancementTracker().grantCriterion(discovery, "caught");
        }
    }
}
