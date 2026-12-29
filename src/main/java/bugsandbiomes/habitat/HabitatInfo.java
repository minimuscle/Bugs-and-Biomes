package bugsandbiomes.habitat;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.WildSpawns;
import bugsandbiomes.client.HabitatScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record HabitatInfo(CompoundTag data) implements CustomPacketPayload {
    static final Type<HabitatInfo> TYPE = new Type<>(BugsAndBiomes.id("habitat_info"));
    @Override public Type<HabitatInfo> type() { return TYPE; }
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE,StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG,HabitatInfo::data,HabitatInfo::new),
                (packet,context) -> HabitatScreen.receive(packet.data));
    }
    public static void highlight(ServerPlayer player,Hammer.Plan plan) {
        var data=new CompoundTag();
        data.putString("kind",plan.kind().name());
        data.putLong("root",plan.root().asLong());
        data.putString("rotation",plan.rotation().name());
        PacketDistributor.sendToPlayer(player,new HabitatInfo(data));
    }
    public static void open(ServerPlayer player,HabitatPart part) {
        var level=player.serverLevel();
        var data=new CompoundTag();
        data.putString("kind",part.kind.name());
        data.putString("biome",level.getBiome(part.root).unwrapKey().orElseThrow().location().getPath().replace('_',' '));
        data.putString("status",!part.kind.active(level.getDayTime()) ? part.kind==Habitat.SHEET?"Waiting for night":"Waiting for day"
                : part.suppressed(level)?"Overlapping habitat":"Active");
        data.putBoolean("rain",level.isRainingAt(part.root.above(5)));
        data.putInt("remaining",part.remaining());
        data.putIntArray("counts",WildSpawns.survey(level,part));
        PacketDistributor.sendToPlayer(player,new HabitatInfo(data));
    }
}
