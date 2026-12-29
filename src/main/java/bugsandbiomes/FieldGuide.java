package bugsandbiomes;

import bugsandbiomes.client.FieldGuideScreen;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;

public final class FieldGuide extends Item {
    private static final String DISCOVERIES = "discoveries/";

    public FieldGuide() {
        super(new Properties().stacksTo(1));
    }

    public record Open(List<String> caught, net.minecraft.nbt.CompoundTag journal) implements CustomPacketPayload {
        static final Type<Open> TYPE = new Type<>(BugsAndBiomes.id("open_field_guide"));

        @Override
        public Type<Open> type() { return TYPE; }
    }

    public static void registerPayload(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Open.TYPE,
                StreamCodec.composite(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Open::caught,
                        ByteBufCodecs.COMPOUND_TAG, Open::journal, Open::new),
                (packet, context) -> FieldGuideScreen.open(packet.caught(), packet.journal()));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        // Hidden advancements aren't necessarily present on the client. Snapshot this reader's progress on use.
        if (player instanceof ServerPlayer reader) {
            List<String> caught = reader.serverLevel().getServer().getAdvancements().getAllAdvancements().stream()
                    .filter(holder -> holder.id().getNamespace().equals(BugsAndBiomes.MOD_ID)
                            && holder.id().getPath().startsWith(DISCOVERIES))
                    .filter(holder -> reader.getAdvancements().getOrStartProgress(holder).isDone())
                    .map(holder -> holder.id().getPath().substring(DISCOVERIES.length()))
                    .toList();
            PacketDistributor.sendToPlayer(reader, new Open(caught, Research.journal(reader).copy()));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    public static void recordCatch(ServerPlayer player, ResourceLocation bugId) {
        AdvancementHolder discovery = player.serverLevel().getServer().getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath(bugId.getNamespace(), DISCOVERIES + bugId.getPath()));
        if (discovery != null) {
            player.getAdvancements().award(discovery, "caught");
        }
    }
}
