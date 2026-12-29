package bugsandbiomes.exhibit;

import bugsandbiomes.*;
import bugsandbiomes.client.ExhibitScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record ExhibitInfo(CompoundTag data) implements CustomPacketPayload {
    static final Type<ExhibitInfo> TYPE = new Type<>(BugsAndBiomes.id("exhibit_info"));
    @Override public Type<ExhibitInfo> type() { return TYPE; }

    public record Action(BlockPos pos, String name) implements CustomPacketPayload {
        static final Type<Action> TYPE = new Type<>(BugsAndBiomes.id("exhibit_action"));
        @Override public Type<Action> type() { return TYPE; }
        void apply(ServerPlayer player) {
            var level = player.serverLevel();
            if (!player.mayBuild() || !player.canInteractWithBlock(pos,1) || !level.hasChunkAt(pos)
                    || !level.mayInteract(player,pos) || !level.getBlockState(pos).is(ExhibitBlock.CORE.get())
                    || player.getCooldowns().isOnCooldown(ExhibitBlock.CORE.get().asItem())) return;
            player.getCooldowns().addCooldown(ExhibitBlock.CORE.get().asItem(),8);
            var exhibits=Exhibits.get(level);
            var result=exhibits.scan(level,pos);
            var room=exhibits.core(pos);
            String clean=net.minecraft.util.StringUtil.filterText(name).strip();
            if (room!=null && !clean.isBlank()) {
                room.name=clean;
                exhibits.setDirty();
            }
            show(player,pos,false,room,result);
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar=event.registrar("1");
        registrar.playToClient(TYPE,StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG,ExhibitInfo::data,ExhibitInfo::new),
                (packet,context)->ExhibitScreen.receive(packet.data));
        registrar.playToServer(Action.TYPE,StreamCodec.composite(BlockPos.STREAM_CODEC,Action::pos,
                ByteBufCodecs.stringUtf8(32),Action::name,Action::new),
                (packet,context)->packet.apply((ServerPlayer)context.player()));
    }

    public static void open(ServerPlayer player,BlockPos pos,boolean plaque) {
        var level=player.serverLevel();
        var exhibits=Exhibits.get(level);
        var room=plaque ? exhibits.at(pos) : exhibits.core(pos);
        if (plaque && room==null) {
            player.displayClientMessage(Component.literal("Place this plaque inside a registered exhibit"),true);
            return;
        }
        var result=room==null ? new Exhibits.Result("Scan starts above the core",null)
                : exhibits.scan(level,room.core);
        show(player,pos,plaque,room,result);
    }

    private static void show(ServerPlayer player,BlockPos pos,boolean plaque,Exhibits.Room room,Exhibits.Result result) {
        var data=new CompoundTag();
        data.putLong("pos",pos.asLong());
        data.putBoolean("plaque",plaque);
        data.putString("status",result.valid() ? "Enclosure registered" : result.error());
        if (result.problem()!=null) data.putLong("problem",result.problem().asLong());
        if (room!=null) {
            data.putString("name",room.name);
            data.putInt("count",room.size());
            data.putInt("capacity",room.capacity());
            data.putInt("volume",room.volume());
            if (!plaque) data.putLongArray("cells",room.cells.stream().mapToLong(BlockPos::asLong).toArray());
            var counts=new CompoundTag();
            var research=new CompoundTag();
            var journal=Research.journal(player);
            for (String species : room.residents.values()) {
                counts.putInt(species,counts.getInt(species)+1);
                if (plaque) research.putInt(species,journal.getInt(species) | Dissection.findings(journal,species)<<8);
            }
            data.put("counts",counts);
            data.put("research",research);
        }
        PacketDistributor.sendToPlayer(player,new ExhibitInfo(data));
    }
}
