package net.susu609.the8dungeon.init;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Spider;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.world.entity.GraveKnight;
import net.susu609.the8dungeon.world.entity.MerchantEntity;
import net.susu609.the8dungeon.world.entity.TargetDummyEntity;
import net.susu609.the8dungeon.world.level.block.entity.ChestEntity;
import net.susu609.the8dungeon.world.level.block.entity.GateEntity;
import net.susu609.the8dungeon.world.level.block.entity.PedestalEntity;
import net.susu609.the8dungeon.world.level.block.entity.event.AncientShrineEntity;
import net.susu609.the8dungeon.world.level.block.entity.event.JammedChestEntity;
import net.susu609.the8dungeon.world.level.block.entity.event.UnknownElixirEntity;

import static net.minecraft.world.entity.MobCategory.MISC;

/**
 * Toàn bộ đăng ký entity của mod nằm ở đây.
 */
public final class ModEntitiesRegistry {

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Susu609Mod.MODID);

    public static final RegistryObject<EntityType<PedestalEntity>> PEDESTAL = ENTITIES.register("pedestal", () -> Builder.of(PedestalEntity::new, MISC).sized(1.0F, 1.0F).build("pedestal"));

    public static final RegistryObject<EntityType<TargetDummyEntity>> TARGET_DUMMY = ENTITIES.register("target_dummy", () -> Builder.of(TargetDummyEntity::new, MISC).sized(0.8F, 2.0F).build("target_dummy"));
    public static final RegistryObject<EntityType<ChestEntity>>
            CHEST =
            ENTITIES.register("chest",
                    () -> Builder.of(
                                    ChestEntity::new,
                                    MISC)
                            .sized(0.875F,
                                    0.9375F)
                            .build("chest"));
    // Cửa hầm ngục 2x3x1 block. sized(rộng, cao): hitbox mặc định vuông 2x2x3;
    // GateEntity.size() + PropEntity.makeBoundingBox() thu lại đúng 2x3x1 và xoay theo hướng cửa.
    public static final RegistryObject<EntityType<GateEntity>> GATE = ENTITIES.register("gate", () -> Builder.of(GateEntity::new, MISC).sized(2.0F, 3.0F).build("gate"));

    public static final RegistryObject<EntityType<GraveKnight>> GRAVE_KNIGHT = ENTITIES.register("grave_knight", () -> Builder.of(GraveKnight::new, MobCategory.MONSTER).sized(0.6F * GraveKnight.SCALE, 1.95F * GraveKnight.SCALE)   // hitbox zombie × 1.1
            .build("grave_knight"));

    // Vanilla Spider (model, texture, AI) at
    // 50% size: hitbox 1.4x0.9 -> 0.7x0.45.
    // The renderer scales the model to match.
    public static final RegistryObject<EntityType<Spider>>
            SMALL_SPIDER =
            ENTITIES.register("small_spider",
                    () -> Builder.of(
                                    Spider::new,
                                    MobCategory.MONSTER)
                            .sized(1.4F * 0.5F,
                                    0.9F * 0.5F)
                            .clientTrackingRange(
                                    8)
                            .build("small_spider"));

    /** Shop room NPC (villager size). */
    public static final RegistryObject<EntityType<MerchantEntity>>
            MERCHANT = ENTITIES.register("merchant",
            () -> Builder.of(MerchantEntity::new,
                            MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .build("merchant"));
    public static final RegistryObject<EntityType<JammedChestEntity>>
            JAMMED_CHEST =
            ENTITIES.register(
                    "jammed_chest",
                    () -> Builder.of(
                                    JammedChestEntity::new,
                                    MISC
                            )
                            .sized(0.875F,
                                    0.9375F)
                            .build("jammed_chest")
            );

    public static final RegistryObject<EntityType<UnknownElixirEntity>>
            UNKNOWN_ELIXIR =
            ENTITIES.register(
                    "unknown_elixir",
                    () -> Builder.of(
                                    UnknownElixirEntity::new,
                                    MISC
                            )
                            .sized(0.6F, 1.0F)
                            .build("unknown_elixir")
            );

    public static final RegistryObject<EntityType<AncientShrineEntity>>
            ANCIENT_SHRINE =
            ENTITIES.register(
                    "ancient_shrine",
                    () -> Builder.of(
                                    AncientShrineEntity::new,
                                    MISC
                            )
                            .sized(1.0F, 1.5F)
                            .build("ancient_shrine")
            );

    private ModEntitiesRegistry() {
    }

    /**
     * Gọi một lần trong constructor của mod, với mod event bus.
     */
    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        bus.addListener(ModEntitiesRegistry::onAttributes);
    }

    private static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(GRAVE_KNIGHT.get(), GraveKnight.createAttributes().build());

        event.put(TARGET_DUMMY.get(), TargetDummyEntity.createAttributes().build());

        event.put(MERCHANT.get(),
                MerchantEntity.createAttributes()
                        .build());

        event.put(SMALL_SPIDER.get(),
                Spider.createAttributes()
                        .build());
    }
}