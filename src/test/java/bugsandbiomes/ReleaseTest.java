package bugsandbiomes;

import bugsandbiomes.exhibit.Exhibits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder
@PrefixGameTestTemplate(false)
public class ReleaseTest {
    @GameTest(template="bastion/mobs/empty")
    public static void releaseGrace(GameTestHelper helper) {
        var level=helper.getLevel();
        var exhibits=Exhibits.get(level);
        for (String name : new String[]{"ladybug","monarch_butterfly"}) {
            var type=BuiltInRegistries.ENTITY_TYPE.get(BugsAndBiomes.id(name));
            var bug=(Mob)type.create(level);
            bug.setPos(helper.absolutePos(BlockPos.ZERO).above(16).getCenter());
            helper.assertTrue(exhibits.release(level,bug,null),"Release "+name);
            var tick=new EntityTickEvent.Post(bug);
            for (int i=0;i<1199;i++) Exhibits.tick(tick);
            helper.assertTrue(bug.isPersistenceRequired() && !bug.removeWhenFarAway(17000)
                    && !WildSpawns.wild(bug),"Protected until one minute "+name);
            var save=bug.saveWithoutId(new CompoundTag());
            var copy=(Mob)type.create(level);
            copy.load(save);
            helper.assertTrue(copy.isPersistenceRequired(),"Grace lost on reload");
            Exhibits.tick(new EntityTickEvent.Post(copy));
            Exhibits.tick(tick);
            for (Mob released : new Mob[]{bug,copy}) {
                helper.assertTrue(released.isAlive() && !released.isPersistenceRequired()
                        && released.removeWhenFarAway(17000) && !WildSpawns.wild(released),"Normal despawn eligibility "+name);
            }
            var expired=(Mob)type.create(level);
            expired.load(bug.saveWithoutId(new CompoundTag()));
            helper.assertTrue(!expired.isPersistenceRequired() && !WildSpawns.wild(expired),"Expired release reloaded");
            save.remove("ReleaseGraceTicks");
            save.putBoolean("PersistenceRequired",true);
            var legacy=(Mob)type.create(level);
            legacy.load(save);
            for (int i=0;i<1200;i++) Exhibits.tick(new EntityTickEvent.Post(legacy));
            helper.assertTrue(!legacy.isPersistenceRequired() && !WildSpawns.wild(legacy),"Legacy release");
            save.putString("CustomName","\"Poppy\"");
            var named=(Mob)type.create(level);
            named.load(save);
            for (int i=0;i<1200;i++) Exhibits.tick(new EntityTickEvent.Post(named));
            helper.assertTrue(named.hasCustomName() && named.isPersistenceRequired() && !WildSpawns.wild(named),"Name tag persistence");
            bug.discard();
        }
        helper.succeed();
    }
}
