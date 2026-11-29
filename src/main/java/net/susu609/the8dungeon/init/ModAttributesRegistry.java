package net.susu609.the8dungeon.init;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.susu609.the8dungeon.Susu609Mod;

public class ModAttributesRegistry {
    public static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(ForgeRegistries.ATTRIBUTES, Susu609Mod.MODID);

    public static final RegistryObject<Attribute> STR = registerStat("strength");
    public static final RegistryObject<Attribute> DEX = registerStat("dexterity");
    public static final RegistryObject<Attribute> CON = registerStat("constitution");
    public static final RegistryObject<Attribute> INT = registerStat("intelligence");
    public static final RegistryObject<Attribute> SPD = registerStat("speed");
    public static final RegistryObject<Attribute> CHA = registerStat("charisma");
    public static final RegistryObject<Attribute> LCK = registerStat("luck");

    private static RegistryObject<Attribute> registerStat(String s) {
        return ATTRIBUTES.register(s, () -> new RangedAttribute("attribute.name.susu609." + s, 5.0D, 0.0D, 100.0D).setSyncable(true));
    }

    private static void onAttributes(EntityAttributeModificationEvent e) {
        for (EntityType<? extends LivingEntity> type : e.getTypes()) {
            e.add(type, STR.get());
            e.add(type, DEX.get());
            e.add(type, CON.get());
            e.add(type, INT.get());
            e.add(type, SPD.get());
            e.add(type, CHA.get());
            e.add(type, LCK.get());
        }
    }

    public static void register(IEventBus bus) {
        ATTRIBUTES.register(bus);
        bus.addListener(ModAttributesRegistry::onAttributes);
    }
}