package bugsandbiomes.village;

import bugsandbiomes.BugsAndBiomes;
import bugsandbiomes.block.ExaminationBlock;
import bugsandbiomes.mixin.VillagePoolAccess;
import com.google.common.collect.ImmutableSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.BasicItemListing;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.List;
import java.util.function.Supplier;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class Entomologist {
    private static final DeferredRegister<PoiType> SITES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE,BugsAndBiomes.MOD_ID);
    private static final DeferredRegister<VillagerProfession> JOBS = DeferredRegister.create(Registries.VILLAGER_PROFESSION,BugsAndBiomes.MOD_ID);
    private static final DeferredHolder<PoiType,PoiType> TABLE =
            SITES.register("entomologist", () -> new PoiType(BugsAndBiomes.TABLE.get().getStateDefinition().getPossibleStates()
                    .stream().filter(state -> state.getValue(ExaminationBlock.PART)!=ChestType.RIGHT)
                    .collect(ImmutableSet.toImmutableSet()),1,1));
    public static final Supplier<VillagerProfession> JOB = JOBS.register("entomologist",
            () -> new VillagerProfession("bugsandbiomes:entomologist",site->site.is(TABLE.getKey()),site->site.is(TABLE.getKey()),
                    ImmutableSet.of(),ImmutableSet.of(),SoundEvents.BOOK_PAGE_TURN));

    public static void register(IEventBus bus) {
        SITES.register(bus);
        JOBS.register(bus);
        NeoForge.EVENT_BUS.addListener(Entomologist::trades);
        NeoForge.EVENT_BUS.addListener(Entomologist::cottages);
    }

    private static ItemStack stack(String id,int count) {
        return new ItemStack(BuiltInRegistries.ITEM.get(BugsAndBiomes.id(id)),count);
    }

    private static void trades(VillagerTradesEvent event) {
        if (event.getType()!=JOB.get()) return;
        var trades=event.getTrades();
        trades.get(1).add(new BasicItemListing(new ItemStack(Items.STRING,12),new ItemStack(Items.EMERALD),12,2,.05f));
        trades.get(1).add(new BasicItemListing(3,stack("bug_net",1),6,1,.05f));
        trades.get(2).add(new BasicItemListing(stack("ladybug",1),new ItemStack(Items.EMERALD),8,10,.05f));
        trades.get(2).add(new BasicItemListing(2,stack("insect_mesh",8),12,5,.05f));
        trades.get(3).add(new BasicItemListing(stack("wing_scales",4),new ItemStack(Items.EMERALD,2),8,20,.05f));
        trades.get(3).add(new BasicItemListing(5,stack("dome",1),6,10,.05f));
        trades.get(4).add(new BasicItemListing(stack("chitin",5),new ItemStack(Items.EMERALD,3),6,30,.05f));
        trades.get(4).add(new BasicItemListing(9,stack("uv_lamp",1),4,15,.05f));
        trades.get(5).add(new BasicItemListing(16,stack("breeding_terrarium",1),3,30,.05f));
        trades.get(5).add(new BasicItemListing(20,stack("habitat_core",1),3,30,.05f));
    }

    public static final List<String> STYLES = List.of("plains","desert","savanna","taiga","snowy");

    public static ResourceLocation cottage(String style) {
        return BugsAndBiomes.id("village/"+style+"/entomologist");
    }

    private static void cottages(ServerAboutToStartEvent event) {
        // Add to each server's expanded selection list before generation. Leave datapack definitions intact.
        var pools=event.getServer().registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
        for (String style : STYLES) {
            var pool=pools.get(ResourceLocation.withDefaultNamespace("village/"+style+"/houses"));
            if (pool==null) continue;
            var entries=((VillagePoolAccess)pool).bugsandbiomes$templates();
            var house=new CottageElement(cottage(style));
            int weight=style.equals("snowy") ? 3 : 12;
            entries.addAll(java.util.Collections.nCopies(weight,house));
        }
    }
}
