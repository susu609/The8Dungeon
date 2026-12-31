package net.susu609.the8dungeon.init;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.event.DerivedStatHandler;
import net.susu609.the8dungeon.stat.MonsterStats;

public class ModAttributesRegistry {
    public static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(ForgeRegistries.ATTRIBUTES, Susu609Mod.MODID);

    public static final RegistryObject<Attribute> STR = registerStat("strength");
    public static final RegistryObject<Attribute> DEX = registerStat("dexterity");
    public static final RegistryObject<Attribute> CON = registerStat("constitution");
    public static final RegistryObject<Attribute> INT = registerStat("intelligence");
    public static final RegistryObject<Attribute> SPD = registerStat("speed");
    public static final RegistryObject<Attribute> CHA = registerStat("charisma");
    public static final RegistryObject<Attribute> LCK = registerStat("luck");
    public static final RegistryObject<Attribute> MAX_MANA = registerResource("max_mana", 20, 10000);
    public static final RegistryObject<Attribute> MANA_REGEN = registerResource("mana_regen", 1, 1000);
    public static final RegistryObject<Attribute> MAX_STAMINA = registerResource("max_stamina", 20, 10000);
    public static final RegistryObject<Attribute> STAMINA_REGEN = registerResource("stamina_regen", 4, 1000);

    private static RegistryObject<Attribute> registerResource(String name, double value, double max) {
        return ATTRIBUTES.register(name, () -> new RangedAttribute("attribute.name.susu609." + name, value, 0, max).setSyncable(true));
    }

    private static RegistryObject<Attribute> registerStat(String s) {
        return ATTRIBUTES.register(s, () -> new RangedAttribute("attribute.name.susu609." + s, 5.0D, 0.0D, 100.0D).setSyncable(true));
    }


    private static void onAttributes(EntityAttributeModificationEvent e) {
        for (EntityType<? extends LivingEntity> type : e.getTypes()) {

            MonsterStats stats = MonsterStats.get(type);

            e.add(type, STR.get(), stats.str);
            e.add(type, DEX.get(), stats.dex);
            e.add(type, CON.get(), stats.con);
            e.add(type, INT.get(), stats.intel);
            e.add(type, SPD.get(), stats.spd);
            e.add(type, CHA.get(), stats.cha);
            e.add(type, LCK.get(), stats.lck);
            e.add(type, MAX_MANA.get(),
                    stats.cha *
                            DerivedStatHandler.MANA_PER_CHA);
            e.add(type, MANA_REGEN.get(),
                    stats.intel *
                            DerivedStatHandler.MANA_REGEN_PER_INT);
            e.add(type, MAX_STAMINA.get(),
                    stats.con *
                            DerivedStatHandler.STAMINA_PER_CON);
            e.add(type, STAMINA_REGEN.get(),
                    stats.spd *
                            DerivedStatHandler.STAMINA_REGEN_PER_SPD);
            e.add(type, Attributes.MAX_HEALTH,
                    Math.max(1.0D, stats.con *
                            DerivedStatHandler.HEALTH_PER_CON));
            e.add(type, Attributes.MAX_HEALTH,
                    Math.max(1.0D, stats.con *
                            DerivedStatHandler.HEALTH_PER_CON));
        }
    }

    public static void register(IEventBus bus) {
        ATTRIBUTES.register(bus);
        bus.addListener(ModAttributesRegistry::onAttributes);
    }
}