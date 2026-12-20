# Kiến trúc mã

> File này được sinh tự động bởi `tools/gen_architecture.py`. Đừng sửa tay.

- Package gốc: `net.susu609.the8dungeon`
- 186 class/kiểu Java, 26583 dòng, 551 phụ thuộc nội bộ

Mũi tên `A --> B` nghĩa là A có dùng tới B. Khối bo tròn là entry point `@Mod`.

```mermaid
flowchart LR
  subgraph pkg__g_c_["(gốc)"]
    Susu609Mod(["Susu609Mod<br/><small>class · 124 dòng</small>"])
  end
  subgraph pkg_character["character"]
    CharacterApply["CharacterApply<br/><small>class · 135 dòng</small>"]
    CharacterClass["CharacterClass<br/><small>enum · 24 dòng</small>"]
    CharacterCreation["CharacterCreation<br/><small>class · 164 dòng</small>"]
    CharacterTrait["CharacterTrait<br/><small>enum · 45 dòng</small>"]
    StarterItem["StarterItem<br/><small>enum · 38 dòng</small>"]
  end
  subgraph pkg_client["client"]
    AttackSlow["AttackSlow<br/><small>class · 69 dòng</small>"]
    DoorAutoWalk["DoorAutoWalk<br/><small>class · 136 dòng</small>"]
    PendingCharacter["PendingCharacter<br/><small>class · 43 dòng</small>"]
    RuneItemProperties["RuneItemProperties<br/><small>class · 52 dòng</small>"]
  end
  subgraph pkg_client_animation_definitions["client.animation.definitions"]
    ChestAnimation["ChestAnimation<br/><small>class · 46 dòng</small>"]
    GateAnimation["GateAnimation<br/><small>class · 14 dòng</small>"]
    TargetDummyAnimation["TargetDummyAnimation<br/><small>class · 10 dòng</small>"]
  end
  subgraph pkg_client_effect["client.effect"]
    ClientEffectStacks["ClientEffectStacks<br/><small>class · 59 dòng</small>"]
  end
  subgraph pkg_client_gui["client.gui"]
    EventClientHandler["EventClientHandler<br/><small>class · 38 dòng</small>"]
    MiniMapOverlay["MiniMapOverlay<br/><small>class · 198 dòng</small>"]
    ResourceHudOverlay["ResourceHudOverlay<br/><small>class · 217 dòng</small>"]
    RuneInventoryPanel["RuneInventoryPanel<br/><small>class · 76 dòng</small>"]
    ScreenUtil["ScreenUtil<br/><small>class · 16 dòng</small>"]
  end
  subgraph pkg_client_gui_screens["client.gui.screens"]
    CharacterScreen["CharacterScreen<br/><small>class · 960 dòng</small>"]
    EventScreen["EventScreen<br/><small>class · 186 dòng</small>"]
    ModTitleScreen["ModTitleScreen<br/><small>class · 492 dòng</small>"]
    ShopSellScreen["ShopSellScreen<br/><small>class · 148 dòng</small>"]
    TitleScreenHook["TitleScreenHook<br/><small>class · 24 dòng</small>"]
    TitleScreenInterface["TitleScreenInterface<br/><small>interface · 13 dòng</small>"]
  end
  subgraph pkg_client_gui_widget_character["client.gui.widget.character"]
    CharacterChoiceWidget["CharacterChoiceWidget<br/><small>class · 123 dòng</small>"]
    CharacterPreview["CharacterPreview<br/><small>class · 65 dòng</small>"]
    CharacterTheme["CharacterTheme<br/><small>class · 213 dòng</small>"]
    ItemSlotWidget["ItemSlotWidget<br/><small>class · 57 dòng</small>"]
    TraitWidget["TraitWidget<br/><small>class · 54 dòng</small>"]
  end
  subgraph pkg_client_light["client.light"]
    DynamicLightMath["DynamicLightMath<br/><small>class · 95 dòng</small>"]
    DynamicLightRenderer["DynamicLightRenderer<br/><small>interface · 14 dòng</small>"]
    DynamicLights["DynamicLights<br/><small>class · 336 dòng</small>"]
  end
  subgraph pkg_client_model["client.model"]
    ChestModel["ChestModel<br/><small>class · 156 dòng</small>"]
    GateModel["GateModel<br/><small>class · 76 dòng</small>"]
    GraveKnightModel["GraveKnightModel<br/><small>class · 24 dòng</small>"]
    PedestalModel["PedestalModel<br/><small>class · 47 dòng</small>"]
    TargetDummyModel["TargetDummyModel<br/><small>class · 90 dòng</small>"]
  end
  subgraph pkg_client_particle["client.particle"]
    BurnEffectVisuals["BurnEffectVisuals<br/><small>class · 173 dòng</small>"]
    BurnParticle["BurnParticle<br/><small>class · 166 dòng</small>"]
    BurnVisuals["BurnVisuals<br/><small>class · 125 dòng</small>"]
    ModParticleProviders["ModParticleProviders<br/><small>class · 38 dòng</small>"]
  end
  subgraph pkg_client_renderer_combat["client.renderer.combat"]
    FloatingDamageRenderer["FloatingDamageRenderer<br/><small>class · 109 dòng</small>"]
  end
  subgraph pkg_client_renderer_entity["client.renderer.entity"]
    ChestRenderer["ChestRenderer<br/><small>class · 89 dòng</small>"]
    GateRenderer["GateRenderer<br/><small>class · 46 dòng</small>"]
    GraveKnightRenderer["GraveKnightRenderer<br/><small>class · 27 dòng</small>"]
    MerchantRenderer["MerchantRenderer<br/><small>class · 41 dòng</small>"]
    PedestalRenderer["PedestalRenderer<br/><small>class · 42 dòng</small>"]
    PropRenderer["PropRenderer<br/><small>class · 40 dòng</small>"]
    SmallSpiderRenderer["SmallSpiderRenderer<br/><small>class · 31 dòng</small>"]
    TargetDummyRenderer["TargetDummyRenderer<br/><small>class · 102 dòng</small>"]
  end
  subgraph pkg_client_wiki["client.wiki"]
    WikiEntityExporter["WikiEntityExporter<br/><small>class · 388 dòng</small>"]
  end
  subgraph pkg_datagen["datagen"]
    ModDataGenerators["ModDataGenerators<br/><small>class · 30 dòng</small>"]
    RuneDescriber["RuneDescriber<br/><small>class · 132 dòng</small>"]
    RuneSemanticAnalyzer["RuneSemanticAnalyzer<br/><small>class · 31 dòng</small>"]
    RuneTextureGenerator["RuneTextureGenerator<br/><small>class · 1265 dòng</small>"]
    RuneTextureProvider["RuneTextureProvider<br/><small>class · 465 dòng</small>"]
    RuneVisualSpec["RuneVisualSpec<br/><small>record · 44 dòng</small>"]
  end
  subgraph pkg_dungeon["dungeon"]
    ChestRewards["ChestRewards<br/><small>class · 437 dòng</small>"]
    DungeonArcherGoal["DungeonArcherGoal<br/><small>class · 216 dòng</small>"]
    DungeonAutoBuild["DungeonAutoBuild<br/><small>class · 54 dòng</small>"]
    DungeonBuilder["DungeonBuilder<br/><small>class · 587 dòng</small>"]
    DungeonClientState["DungeonClientState<br/><small>class · 38 dòng</small>"]
    DungeonCommand["DungeonCommand<br/><small>class · 60 dòng</small>"]
    DungeonEvents["DungeonEvents<br/><small>class · 67 dòng</small>"]
    DungeonInspector["DungeonInspector<br/><small>class · 187 dòng</small>"]
    DungeonLayout["DungeonLayout<br/><small>class · 416 dòng</small>"]
    DungeonParams["DungeonParams<br/><small>record · 60 dòng</small>"]
    DungeonPots["DungeonPots<br/><small>class · 271 dòng</small>"]
    DungeonSavedData["DungeonSavedData<br/><small>class · 159 dòng</small>"]
    DungeonService["DungeonService<br/><small>class · 47 dòng</small>"]
    DungeonShop["DungeonShop<br/><small>class · 830 dòng</small>"]
    DungeonSync["DungeonSync<br/><small>class · 55 dòng</small>"]
    DungeonView["DungeonView<br/><small>record · 55 dòng</small>"]
    EventType["EventType<br/><small>enum · 77 dòng</small>"]
    MobPool["MobPool<br/><small>enum · 87 dòng</small>"]
    RoomClear["RoomClear<br/><small>class · 41 dòng</small>"]
    RoomCombat["RoomCombat<br/><small>class · 128 dòng</small>"]
    RoomEntry["RoomEntry<br/><small>class · 48 dòng</small>"]
    RoomMob["RoomMob<br/><small>enum · 232 dòng</small>"]
    RoomObstacles["RoomObstacles<br/><small>class · 390 dòng</small>"]
    RoomPreset["RoomPreset<br/><small>enum · 40 dòng</small>"]
    RoomRewards["RoomRewards<br/><small>class · 554 dòng</small>"]
    RoomState["RoomState<br/><small>enum · 4 dòng</small>"]
    RoomTag["RoomTag<br/><small>class · 52 dòng</small>"]
    ShopPrices["ShopPrices<br/><small>class · 232 dòng</small>"]
  end
  subgraph pkg_effect["effect"]
    StackingMobEffect["StackingMobEffect<br/><small>class · 251 dòng</small>"]
  end
  subgraph pkg_event["event"]
    BowHandler["BowHandler<br/><small>class · 42 dòng</small>"]
    CombatEvent["CombatEvent<br/><small>class · 238 dòng</small>"]
    DerivedStatHandler["DerivedStatHandler<br/><small>class · 83 dòng</small>"]
    OnEntityTeleport["OnEntityTeleport<br/><small>class · 36 dòng</small>"]
    OnPlayerEventBreakSpeedEvent["OnPlayerEventBreakSpeedEvent<br/><small>class · 30 dòng</small>"]
    ResourceHandler["ResourceHandler<br/><small>class · 61 dòng</small>"]
    TorchPickupHandler["TorchPickupHandler<br/><small>class · 67 dòng</small>"]
  end
  subgraph pkg_gametest["gametest"]
    ChestGameTests["ChestGameTests<br/><small>class · 367 dòng</small>"]
    DoorCrossingGameTests["DoorCrossingGameTests<br/><small>class · 118 dòng</small>"]
    DungeonMobGameTests["DungeonMobGameTests<br/><small>class · 282 dòng</small>"]
    LootGameTests["LootGameTests<br/><small>class · 372 dòng</small>"]
    MeleeRhythmGameTests["MeleeRhythmGameTests<br/><small>class · 188 dòng</small>"]
    OnHitGameTests["OnHitGameTests<br/><small>class · 368 dòng</small>"]
    PotGameTests["PotGameTests<br/><small>class · 432 dòng</small>"]
    PropPushGameTests["PropPushGameTests<br/><small>class · 156 dòng</small>"]
    RoomRewardGameTests["RoomRewardGameTests<br/><small>class · 621 dòng</small>"]
    RuneEffectGameTests["RuneEffectGameTests<br/><small>class · 688 dòng</small>"]
    RunePickupGameTests["RunePickupGameTests<br/><small>class · 175 dòng</small>"]
    ShopGameTests["ShopGameTests<br/><small>class · 480 dòng</small>"]
    StackingEffectGameTests["StackingEffectGameTests<br/><small>class · 88 dòng</small>"]
  end
  subgraph pkg_init["init"]
    ModAttributesRegistry["ModAttributesRegistry<br/><small>class · 66 dòng</small>"]
    ModBlockEntitiesRegistry["ModBlockEntitiesRegistry<br/><small>class · 16 dòng</small>"]
    ModBlocksRegistry["ModBlocksRegistry<br/><small>class · 49 dòng</small>"]
    ModCreativeTabsRegistry["ModCreativeTabsRegistry<br/><small>class · 31 dòng</small>"]
    ModEntitiesRegistry["ModEntitiesRegistry<br/><small>class · 134 dòng</small>"]
    ModEntityRenderersRegistry["ModEntityRenderersRegistry<br/><small>class · 90 dòng</small>"]
    ModItemsRegistry["ModItemsRegistry<br/><small>class · 49 dòng</small>"]
    ModMenusRegistry["ModMenusRegistry<br/><small>class · 33 dòng</small>"]
    ModMobEffectsRegistry["ModMobEffectsRegistry<br/><small>class · 66 dòng</small>"]
    ModParticlesRegistry["ModParticlesRegistry<br/><small>class · 50 dòng</small>"]
  end
  subgraph pkg_mixin["mixin"]
    MobAccessor["MobAccessor<br/><small>interface · 19 dòng</small>"]
    ModAbstractSkeleton["ModAbstractSkeleton<br/><small>class · 86 dòng</small>"]
    ModAttributeMap["ModAttributeMap<br/><small>class · 76 dòng</small>"]
    ModBlockBehaviour["ModBlockBehaviour<br/><small>class · 46 dòng</small>"]
    ModBlockItem["ModBlockItem<br/><small>class · 54 dòng</small>"]
    ModBushBlock["ModBushBlock<br/><small>class · 34 dòng</small>"]
    ModEnderMan["ModEnderMan<br/><small>class · 124 dòng</small>"]
    ModEntityRenderDispatcher["ModEntityRenderDispatcher<br/><small>class · 147 dòng</small>"]
    ModEntityRenderer["ModEntityRenderer<br/><small>class · 44 dòng</small>"]
    ModItem["ModItem<br/><small>class · 66 dòng</small>"]
    ModItemStack["ModItemStack<br/><small>class · 31 dòng</small>"]
    ModLevelRenderer["ModLevelRenderer<br/><small>class · 61 dòng</small>"]
    ModMeleeAttackGoal["ModMeleeAttackGoal<br/><small>class · 253 dòng</small>"]
    ModMob["ModMob<br/><small>class · 25 dòng</small>"]
    ModMushroomBlock["ModMushroomBlock<br/><small>class · 52 dòng</small>"]
    ModPlayer["ModPlayer<br/><small>class · 25 dòng</small>"]
    ModSlime["ModSlime<br/><small>class · 105 dòng</small>"]
    ModSpider["ModSpider<br/><small>class · 44 dòng</small>"]
    ModSpiderAttackGoal["ModSpiderAttackGoal<br/><small>class · 33 dòng</small>"]
    ModSpiderTargetGoal["ModSpiderTargetGoal<br/><small>class · 33 dòng</small>"]
  end
  subgraph pkg_network["network"]
    ClientboundDungeonSeedPacket["ClientboundDungeonSeedPacket<br/><small>class · 44 dòng</small>"]
    ClientboundEffectStacksPacket["ClientboundEffectStacksPacket<br/><small>record · 66 dòng</small>"]
    ClientboundEventResultPacket["ClientboundEventResultPacket<br/><small>record · 79 dòng</small>"]
    ClientboundOpenEventPacket["ClientboundOpenEventPacket<br/><small>record · 113 dòng</small>"]
    ClientboundResourcesPacket["ClientboundResourcesPacket<br/><small>record · 79 dòng</small>"]
    ClientboundRuneListPacket["ClientboundRuneListPacket<br/><small>class · 63 dòng</small>"]
    ClientboundVisitedRoomsPacket["ClientboundVisitedRoomsPacket<br/><small>class · 39 dòng</small>"]
    EventChoiceView["EventChoiceView<br/><small>record · 7 dòng</small>"]
    ServerboundCharacterPacket["ServerboundCharacterPacket<br/><small>class · 141 dòng</small>"]
    ServerboundEventChoicePacket["ServerboundEventChoicePacket<br/><small>record · 105 dòng</small>"]
  end
  subgraph pkg_rune["rune"]
    ClientRuneState["ClientRuneState<br/><small>class · 16 dòng</small>"]
    Halo["Halo<br/><small>enum · 12 dòng</small>"]
    PlayerRunes["PlayerRunes<br/><small>class · 271 dòng</small>"]
    RuneDefinition["RuneDefinition<br/><small>record · 283 dòng</small>"]
    RuneEffectType["RuneEffectType<br/><small>enum · 44 dòng</small>"]
    RuneEffects["RuneEffects<br/><small>class · 742 dòng</small>"]
    RuneMode["RuneMode<br/><small>enum · 60 dòng</small>"]
    RuneRegistry["RuneRegistry<br/><small>class · 143 dòng</small>"]
  end
  subgraph pkg_stat["stat"]
    EntityResources["EntityResources<br/><small>class · 180 dòng</small>"]
    MonsterStats["MonsterStats<br/><small>enum · 131 dòng</small>"]
  end
  subgraph pkg_util["util"]
    LogUtil["LogUtil<br/><small>class · 36 dòng</small>"]
  end
  subgraph pkg_world["world"]
    VoidSpawn["VoidSpawn<br/><small>class · 38 dòng</small>"]
    WorldRandom["WorldRandom<br/><small>class · 68 dòng</small>"]
  end
  subgraph pkg_world_combat["world.combat"]
    CombatDamage["CombatDamage<br/><small>class · 79 dòng</small>"]
  end
  subgraph pkg_world_entity["world.entity"]
    GraveKnight["GraveKnight<br/><small>class · 197 dòng</small>"]
    MerchantEntity["MerchantEntity<br/><small>class · 122 dòng</small>"]
    TargetDummyEntity["TargetDummyEntity<br/><small>class · 174 dòng</small>"]
  end
  subgraph pkg_world_entity_ai["world.entity.ai"]
    Charger["Charger<br/><small>interface · 15 dòng</small>"]
    DashGoal["DashGoal<br/><small>class · 168 dòng</small>"]
    DashSettings["DashSettings<br/><small>record · 15 dòng</small>"]
    PacedMelee["PacedMelee<br/><small>interface · 18 dòng</small>"]
  end
  subgraph pkg_world_inventory["world.inventory"]
    ShopSellMenu["ShopSellMenu<br/><small>class · 223 dòng</small>"]
  end
  subgraph pkg_world_item["world.item"]
    RuneItem["RuneItem<br/><small>class · 78 dòng</small>"]
  end
  subgraph pkg_world_level_block_entity["world.level.block.entity"]
    ChestEntity["ChestEntity<br/><small>class · 314 dòng</small>"]
    ChestVisual["ChestVisual<br/><small>interface · 10 dòng</small>"]
    GateEntity["GateEntity<br/><small>class · 131 dòng</small>"]
    PedestalEntity["PedestalEntity<br/><small>class · 205 dòng</small>"]
    PropEntity["PropEntity<br/><small>class · 152 dòng</small>"]
    RunePickupHandler["RunePickupHandler<br/><small>class · 74 dòng</small>"]
  end
  subgraph pkg_world_level_block_entity_event["world.level.block.entity.event"]
    AncientShrineEntity["AncientShrineEntity<br/><small>class · 77 dòng</small>"]
    EventChoice["EventChoice<br/><small>record · 28 dòng</small>"]
    EventPropEntity["EventPropEntity<br/><small>class · 275 dòng</small>"]
    EventResolution["EventResolution<br/><small>enum · 13 dòng</small>"]
    EventResult["EventResult<br/><small>enum · 6 dòng</small>"]
    JammedChestEntity["JammedChestEntity<br/><small>class · 360 dòng</small>"]
    UnknownElixirEntity["UnknownElixirEntity<br/><small>class · 78 dòng</small>"]
  end
  subgraph pkg_world_torch["world.torch"]
    ModUnlitTorchBlock["ModUnlitTorchBlock<br/><small>class · 22 dòng</small>"]
    ModUnlitWallTorchBlock["ModUnlitWallTorchBlock<br/><small>class · 22 dòng</small>"]
    TorchBurn["TorchBurn<br/><small>class · 397 dòng</small>"]
  end
  AncientShrineEntity --> EventChoice
  AncientShrineEntity --> EventPropEntity
  AncientShrineEntity --> EventResult
  AncientShrineEntity --> ModAttributesRegistry
  AttackSlow --> DungeonClientState
  AttackSlow --> Susu609Mod
  BowHandler --> ModAttributesRegistry
  BowHandler --> Susu609Mod
  BurnEffectVisuals --> BurnVisuals
  BurnEffectVisuals --> ClientEffectStacks
  BurnEffectVisuals --> ModMobEffectsRegistry
  BurnEffectVisuals --> ModParticlesRegistry
  BurnEffectVisuals --> Susu609Mod
  CharacterApply --> CharacterCreation
  CharacterApply --> CharacterTrait
  CharacterApply --> DerivedStatHandler
  CharacterApply --> ModAttributesRegistry
  CharacterApply --> StarterItem
  CharacterApply --> Susu609Mod
  CharacterChoiceWidget --> CharacterTheme
  CharacterCreation --> CharacterClass
  CharacterCreation --> CharacterTrait
  CharacterCreation --> StarterItem
  CharacterScreen --> CharacterClass
  CharacterScreen --> CharacterCreation
  CharacterScreen --> CharacterPreview
  CharacterScreen --> CharacterTheme
  CharacterScreen --> CharacterTrait
  CharacterScreen --> ItemSlotWidget
  CharacterScreen --> ScreenUtil
  CharacterScreen --> StarterItem
  CharacterScreen --> TraitWidget
  ChestEntity --> ChestRewards
  ChestEntity --> ChestVisual
  ChestEntity --> PropEntity
  ChestGameTests --> ChestEntity
  ChestGameTests --> ChestRewards
  ChestGameTests --> ModEntitiesRegistry
  ChestGameTests --> WorldRandom
  ChestModel --> ChestAnimation
  ChestModel --> ChestVisual
  ChestModel --> Susu609Mod
  ChestRenderer --> ChestModel
  ChestRenderer --> ChestVisual
  ChestRewards --> ChestEntity
  ChestRewards --> DungeonLayout
  ChestRewards --> ModAttributesRegistry
  ChestRewards --> ModEntitiesRegistry
  ChestRewards --> RoomObstacles
  ChestRewards --> Susu609Mod
  ChestRewards --> WorldRandom
  ClientboundDungeonSeedPacket --> DungeonClientState
  ClientboundDungeonSeedPacket --> Susu609Mod
  ClientboundEffectStacksPacket --> ClientEffectStacks
  ClientboundEffectStacksPacket --> Susu609Mod
  ClientboundEventResultPacket --> EventClientHandler
  ClientboundEventResultPacket --> EventResolution
  ClientboundEventResultPacket --> Susu609Mod
  ClientboundOpenEventPacket --> EventChoiceView
  ClientboundOpenEventPacket --> EventClientHandler
  ClientboundOpenEventPacket --> Susu609Mod
  ClientboundResourcesPacket --> Susu609Mod
  ClientboundRuneListPacket --> ClientRuneState
  ClientboundRuneListPacket --> Susu609Mod
  ClientboundVisitedRoomsPacket --> DungeonClientState
  ClientboundVisitedRoomsPacket --> Susu609Mod
  CombatDamage --> ModAttributesRegistry
  CombatEvent --> CombatDamage
  CombatEvent --> DungeonView
  CombatEvent --> EntityResources
  CombatEvent --> GraveKnight
  CombatEvent --> ModMobEffectsRegistry
  CombatEvent --> RuneEffects
  CombatEvent --> StackingMobEffect
  CombatEvent --> TorchBurn
  DashGoal --> Charger
  DashGoal --> DashSettings
  DerivedStatHandler --> ModAttributesRegistry
  DerivedStatHandler --> Susu609Mod
  DoorAutoWalk --> DungeonBuilder
  DoorAutoWalk --> DungeonClientState
  DoorAutoWalk --> DungeonLayout
  DoorAutoWalk --> Susu609Mod
  DoorCrossingGameTests --> DungeonBuilder
  DoorCrossingGameTests --> DungeonLayout
  DungeonAutoBuild --> DungeonSavedData
  DungeonAutoBuild --> DungeonService
  DungeonAutoBuild --> Susu609Mod
  DungeonBuilder --> ChestEntity
  DungeonBuilder --> ChestRewards
  DungeonBuilder --> DungeonEvents
  DungeonBuilder --> DungeonLayout
  DungeonBuilder --> DungeonParams
  DungeonBuilder --> DungeonShop
  DungeonBuilder --> GateEntity
  DungeonBuilder --> MobPool
  DungeonBuilder --> ModBlocksRegistry
  DungeonBuilder --> ModEntitiesRegistry
  DungeonBuilder --> PedestalEntity
  DungeonBuilder --> PropEntity
  DungeonBuilder --> RoomMob
  DungeonBuilder --> RoomObstacles
  DungeonBuilder --> RoomPreset
  DungeonBuilder --> RoomTag
  DungeonBuilder --> RuneDefinition
  DungeonBuilder --> RuneRegistry
  DungeonBuilder --> TorchBurn
  DungeonBuilder --> WorldRandom
  DungeonClientState --> DungeonLayout
  DungeonClientState --> DungeonParams
  DungeonClientState --> WorldRandom
  DungeonCommand --> DungeonLayout
  DungeonCommand --> DungeonSavedData
  DungeonCommand --> DungeonService
  DungeonCommand --> DungeonSync
  DungeonCommand --> Susu609Mod
  DungeonEvents --> DungeonBuilder
  DungeonEvents --> DungeonLayout
  DungeonEvents --> EventPropEntity
  DungeonEvents --> EventType
  DungeonEvents --> JammedChestEntity
  DungeonEvents --> ModEntitiesRegistry
  DungeonEvents --> WorldRandom
  DungeonInspector --> DungeonBuilder
  DungeonInspector --> DungeonClientState
  DungeonInspector --> DungeonLayout
  DungeonInspector --> RoomPreset
  DungeonInspector --> Susu609Mod
  DungeonLayout --> DungeonParams
  DungeonLayout --> RoomPreset
  DungeonLayout --> WorldRandom
  DungeonMobGameTests --> CombatDamage
  DungeonMobGameTests --> DungeonArcherGoal
  DungeonMobGameTests --> ModAttributesRegistry
  DungeonMobGameTests --> ModEntitiesRegistry
  DungeonMobGameTests --> MonsterStats
  DungeonMobGameTests --> RoomMob
  DungeonMobGameTests --> RoomTag
  DungeonParams --> DungeonLayout
  DungeonParams --> RoomPreset
  DungeonPots --> DungeonBuilder
  DungeonPots --> ModAttributesRegistry
  DungeonPots --> PropEntity
  DungeonPots --> RoomTag
  DungeonPots --> Susu609Mod
  DungeonSavedData --> RoomRewards
  DungeonSavedData --> RoomState
  DungeonService --> DungeonBuilder
  DungeonService --> DungeonLayout
  DungeonService --> DungeonParams
  DungeonService --> DungeonSavedData
  DungeonService --> RoomState
  DungeonService --> WorldRandom
  DungeonShop --> DungeonLayout
  DungeonShop --> MerchantEntity
  DungeonShop --> ModEntitiesRegistry
  DungeonShop --> ModItemsRegistry
  DungeonShop --> PlayerRunes
  DungeonShop --> RoomPreset
  DungeonShop --> RuneDefinition
  DungeonShop --> RuneDescriber
  DungeonShop --> RuneItem
  DungeonShop --> RuneRegistry
  DungeonShop --> ShopPrices
  DungeonShop --> Susu609Mod
  DungeonShop --> WorldRandom
  DungeonSync --> ClientboundDungeonSeedPacket
  DungeonSync --> ClientboundVisitedRoomsPacket
  DungeonSync --> DungeonSavedData
  DungeonSync --> DungeonView
  DungeonSync --> RoomState
  DungeonSync --> Susu609Mod
  DungeonView --> DungeonBuilder
  DungeonView --> DungeonLayout
  DungeonView --> DungeonSavedData
  DungeonView --> DungeonService
  DynamicLights --> BurnVisuals
  DynamicLights --> ClientEffectStacks
  DynamicLights --> DynamicLightMath
  DynamicLights --> DynamicLightRenderer
  DynamicLights --> ModMobEffectsRegistry
  DynamicLights --> Susu609Mod
  EntityResources --> ModAttributesRegistry
  EntityResources --> RuneEffectType
  EntityResources --> RuneEffects
  EventClientHandler --> ClientboundEventResultPacket
  EventClientHandler --> ClientboundOpenEventPacket
  EventClientHandler --> EventScreen
  EventPropEntity --> ClientboundOpenEventPacket
  EventPropEntity --> EventChoice
  EventPropEntity --> EventChoiceView
  EventPropEntity --> EventResolution
  EventPropEntity --> EventResult
  EventPropEntity --> PropEntity
  EventPropEntity --> Susu609Mod
  EventPropEntity --> WorldRandom
  EventScreen --> EventChoiceView
  EventScreen --> EventResolution
  EventScreen --> ServerboundEventChoicePacket
  EventScreen --> Susu609Mod
  EventType --> EventPropEntity
  EventType --> ModEntitiesRegistry
  EventType --> WorldRandom
  GateEntity --> PropEntity
  GateModel --> GateAnimation
  GateModel --> GateEntity
  GateModel --> Susu609Mod
  GateRenderer --> GateEntity
  GateRenderer --> GateModel
  GraveKnight --> Charger
  GraveKnight --> DashGoal
  GraveKnight --> DashSettings
  GraveKnight --> RoomMob
  GraveKnightModel --> GraveKnight
  GraveKnightRenderer --> GraveKnight
  GraveKnightRenderer --> GraveKnightModel
  ItemSlotWidget --> CharacterChoiceWidget
  ItemSlotWidget --> CharacterTheme
  JammedChestEntity --> ChestEntity
  JammedChestEntity --> ChestRewards
  JammedChestEntity --> ChestVisual
  JammedChestEntity --> EventChoice
  JammedChestEntity --> EventPropEntity
  JammedChestEntity --> EventResult
  JammedChestEntity --> ModAttributesRegistry
  LootGameTests --> ModEntitiesRegistry
  LootGameTests --> RoomMob
  MeleeRhythmGameTests --> PacedMelee
  MeleeRhythmGameTests --> RoomMob
  MeleeRhythmGameTests --> RoomTag
  MerchantEntity --> ShopSellMenu
  MerchantRenderer --> MerchantEntity
  MiniMapOverlay --> DungeonClientState
  MiniMapOverlay --> DungeonLayout
  MiniMapOverlay --> Susu609Mod
  MobPool --> DungeonLayout
  MobPool --> RoomMob
  ModAbstractSkeleton --> DungeonArcherGoal
  ModAttributeMap --> DerivedStatHandler
  ModAttributeMap --> ModAttributesRegistry
  ModAttributeMap --> RuneEffects
  ModAttributeMap --> Susu609Mod
  ModAttributesRegistry --> MonsterStats
  ModAttributesRegistry --> Susu609Mod
  ModBlockBehaviour --> ModBlocksRegistry
  ModBlockBehaviour --> TorchBurn
  ModBlockEntitiesRegistry --> Susu609Mod
  ModBlockItem --> TorchBurn
  ModBlocksRegistry --> ModUnlitTorchBlock
  ModBlocksRegistry --> ModUnlitWallTorchBlock
  ModBlocksRegistry --> Susu609Mod
  ModBushBlock --> DungeonPots
  ModCreativeTabsRegistry --> ModItemsRegistry
  ModCreativeTabsRegistry --> Susu609Mod
  ModDataGenerators --> RuneTextureProvider
  ModDataGenerators --> Susu609Mod
  ModEnderMan --> RoomTag
  ModEntitiesRegistry --> AncientShrineEntity
  ModEntitiesRegistry --> ChestEntity
  ModEntitiesRegistry --> GateEntity
  ModEntitiesRegistry --> GraveKnight
  ModEntitiesRegistry --> JammedChestEntity
  ModEntitiesRegistry --> MerchantEntity
  ModEntitiesRegistry --> PedestalEntity
  ModEntitiesRegistry --> Susu609Mod
  ModEntitiesRegistry --> TargetDummyEntity
  ModEntitiesRegistry --> UnknownElixirEntity
  ModEntityRenderDispatcher --> BurnVisuals
  ModEntityRenderDispatcher --> ClientEffectStacks
  ModEntityRenderDispatcher --> ModMobEffectsRegistry
  ModEntityRenderer --> DynamicLights
  ModEntityRenderersRegistry --> ChestModel
  ModEntityRenderersRegistry --> ChestRenderer
  ModEntityRenderersRegistry --> GateModel
  ModEntityRenderersRegistry --> GateRenderer
  ModEntityRenderersRegistry --> GraveKnightRenderer
  ModEntityRenderersRegistry --> MerchantRenderer
  ModEntityRenderersRegistry --> ModEntitiesRegistry
  ModEntityRenderersRegistry --> PedestalModel
  ModEntityRenderersRegistry --> PedestalRenderer
  ModEntityRenderersRegistry --> PropRenderer
  ModEntityRenderersRegistry --> SmallSpiderRenderer
  ModEntityRenderersRegistry --> TargetDummyModel
  ModEntityRenderersRegistry --> TargetDummyRenderer
  ModItem --> TorchBurn
  ModItemStack --> TorchBurn
  ModItemsRegistry --> ModBlocksRegistry
  ModItemsRegistry --> RuneItem
  ModItemsRegistry --> Susu609Mod
  ModLevelRenderer --> DynamicLightRenderer
  ModLevelRenderer --> DynamicLights
  ModMeleeAttackGoal --> Charger
  ModMeleeAttackGoal --> PacedMelee
  ModMeleeAttackGoal --> RoomTag
  ModMenusRegistry --> ShopSellMenu
  ModMenusRegistry --> Susu609Mod
  ModMob --> CombatDamage
  ModMobEffectsRegistry --> BurnVisuals
  ModMobEffectsRegistry --> ModParticlesRegistry
  ModMobEffectsRegistry --> StackingMobEffect
  ModMobEffectsRegistry --> Susu609Mod
  ModMushroomBlock --> DungeonPots
  ModParticleProviders --> BurnParticle
  ModParticleProviders --> ModParticlesRegistry
  ModParticleProviders --> Susu609Mod
  ModParticlesRegistry --> Susu609Mod
  ModPlayer --> CombatDamage
  ModSlime --> CombatDamage
  ModSlime --> DerivedStatHandler
  ModSlime --> DungeonPots
  ModSlime --> RoomMob
  ModSlime --> RoomTag
  ModSpider --> RoomTag
  ModSpiderAttackGoal --> RoomTag
  ModSpiderTargetGoal --> RoomTag
  ModTitleScreen --> CharacterCreation
  ModTitleScreen --> CharacterScreen
  ModTitleScreen --> PendingCharacter
  ModTitleScreen --> ScreenUtil
  ModTitleScreen --> Susu609Mod
  ModTitleScreen --> TitleScreenInterface
  MonsterStats --> ModAttributesRegistry
  MonsterStats --> ModEntitiesRegistry
  OnEntityTeleport --> DungeonBuilder
  OnEntityTeleport --> DungeonLayout
  OnEntityTeleport --> DungeonView
  OnEntityTeleport --> RoomTag
  OnEntityTeleport --> Susu609Mod
  OnHitGameTests --> ModItemsRegistry
  OnHitGameTests --> ModMobEffectsRegistry
  OnHitGameTests --> StackingMobEffect
  OnHitGameTests --> TorchBurn
  OnPlayerEventBreakSpeedEvent --> DungeonPots
  PedestalEntity --> ModItemsRegistry
  PedestalEntity --> PlayerRunes
  PedestalEntity --> PropEntity
  PedestalEntity --> RuneItem
  PedestalModel --> PedestalEntity
  PedestalModel --> Susu609Mod
  PedestalRenderer --> PedestalEntity
  PedestalRenderer --> PedestalModel
  PendingCharacter --> CharacterCreation
  PendingCharacter --> ServerboundCharacterPacket
  PendingCharacter --> Susu609Mod
  PlayerRunes --> ClientboundRuneListPacket
  PlayerRunes --> DungeonView
  PlayerRunes --> RuneDefinition
  PlayerRunes --> RuneEffects
  PlayerRunes --> RuneRegistry
  PlayerRunes --> Susu609Mod
  PotGameTests --> DungeonBuilder
  PotGameTests --> DungeonPots
  PotGameTests --> ModItemsRegistry
  PotGameTests --> RoomTag
  PropPushGameTests --> GateEntity
  PropPushGameTests --> ModEntitiesRegistry
  PropRenderer --> PropEntity
  ResourceHandler --> ClientboundResourcesPacket
  ResourceHandler --> DungeonView
  ResourceHandler --> EntityResources
  ResourceHandler --> ModAttributesRegistry
  ResourceHandler --> Susu609Mod
  ResourceHudOverlay --> ClientboundResourcesPacket
  ResourceHudOverlay --> DungeonClientState
  ResourceHudOverlay --> Susu609Mod
  RoomClear --> DungeonLayout
  RoomClear --> DungeonView
  RoomClear --> RoomCombat
  RoomClear --> RoomState
  RoomClear --> RoomTag
  RoomClear --> Susu609Mod
  RoomCombat --> DungeonBuilder
  RoomCombat --> DungeonLayout
  RoomCombat --> DungeonSync
  RoomCombat --> DungeonView
  RoomCombat --> GateEntity
  RoomCombat --> RoomRewards
  RoomCombat --> RoomState
  RoomCombat --> RoomTag
  RoomCombat --> RuneEffects
  RoomEntry --> DungeonBuilder
  RoomEntry --> DungeonLayout
  RoomEntry --> DungeonView
  RoomEntry --> RoomCombat
  RoomEntry --> RoomRewards
  RoomEntry --> RoomState
  RoomEntry --> Susu609Mod
  RoomMob --> DerivedStatHandler
  RoomMob --> DungeonArcherGoal
  RoomMob --> GraveKnight
  RoomMob --> MobAccessor
  RoomMob --> ModEntitiesRegistry
  RoomMob --> MonsterStats
  RoomMob --> Susu609Mod
  RoomObstacles --> DungeonLayout
  RoomObstacles --> RoomPreset
  RoomObstacles --> WorldRandom
  RoomRewardGameTests --> ChestEntity
  RoomRewardGameTests --> ChestRewards
  RoomRewardGameTests --> DungeonBuilder
  RoomRewardGameTests --> DungeonLayout
  RoomRewardGameTests --> DungeonParams
  RoomRewardGameTests --> DungeonSavedData
  RoomRewardGameTests --> ModEntitiesRegistry
  RoomRewardGameTests --> RoomRewards
  RoomRewardGameTests --> WorldRandom
  RoomRewards --> ChestEntity
  RoomRewards --> ChestRewards
  RoomRewards --> DungeonBuilder
  RoomRewards --> DungeonLayout
  RoomRewards --> DungeonSavedData
  RoomRewards --> DungeonView
  RoomRewards --> ModAttributesRegistry
  RoomRewards --> RoomPreset
  RoomRewards --> Susu609Mod
  RoomRewards --> WorldRandom
  RoomTag --> DungeonLayout
  RuneDefinition --> RuneEffectType
  RuneDefinition --> RuneMode
  RuneDescriber --> RuneDefinition
  RuneEffectGameTests --> DerivedStatHandler
  RuneEffectGameTests --> DungeonBuilder
  RuneEffectGameTests --> DungeonLayout
  RuneEffectGameTests --> DungeonSavedData
  RuneEffectGameTests --> DungeonView
  RuneEffectGameTests --> EntityResources
  RuneEffectGameTests --> ModAttributesRegistry
  RuneEffectGameTests --> PlayerRunes
  RuneEffectGameTests --> RoomCombat
  RuneEffectGameTests --> RoomState
  RuneEffectGameTests --> RoomTag
  RuneEffectGameTests --> RuneEffects
  RuneEffectGameTests --> RuneRegistry
  RuneEffectType --> Halo
  RuneEffects --> DerivedStatHandler
  RuneEffects --> DungeonLayout
  RuneEffects --> DungeonView
  RuneEffects --> ModAttributesRegistry
  RuneEffects --> PlayerRunes
  RuneEffects --> RoomState
  RuneEffects --> RoomTag
  RuneEffects --> RuneDefinition
  RuneEffects --> RuneEffectType
  RuneEffects --> RuneMode
  RuneEffects --> Susu609Mod
  RuneInventoryPanel --> ClientRuneState
  RuneInventoryPanel --> ModItemsRegistry
  RuneInventoryPanel --> RuneItem
  RuneInventoryPanel --> Susu609Mod
  RuneItem --> RuneDefinition
  RuneItem --> RuneDescriber
  RuneItem --> RuneRegistry
  RuneItem --> Susu609Mod
  RuneItemProperties --> ModItemsRegistry
  RuneItemProperties --> RuneDefinition
  RuneItemProperties --> RuneItem
  RuneItemProperties --> RuneRegistry
  RuneItemProperties --> Susu609Mod
  RunePickupGameTests --> ModEntitiesRegistry
  RunePickupGameTests --> PedestalEntity
  RunePickupGameTests --> PlayerRunes
  RunePickupGameTests --> RuneDefinition
  RunePickupGameTests --> RuneRegistry
  RunePickupHandler --> PedestalEntity
  RunePickupHandler --> Susu609Mod
  RuneRegistry --> RuneDefinition
  RuneRegistry --> RuneEffectType
  RuneSemanticAnalyzer --> RuneDefinition
  RuneSemanticAnalyzer --> RuneVisualSpec
  RuneTextureGenerator --> Halo
  RuneTextureGenerator --> RuneVisualSpec
  RuneTextureProvider --> Halo
  RuneTextureProvider --> RuneDefinition
  RuneTextureProvider --> RuneRegistry
  RuneTextureProvider --> RuneSemanticAnalyzer
  RuneTextureProvider --> RuneTextureGenerator
  RuneTextureProvider --> RuneVisualSpec
  RuneTextureProvider --> Susu609Mod
  RuneVisualSpec --> Halo
  RuneVisualSpec --> RuneEffectType
  RuneVisualSpec --> RuneMode
  ServerboundCharacterPacket --> CharacterApply
  ServerboundCharacterPacket --> CharacterClass
  ServerboundCharacterPacket --> CharacterCreation
  ServerboundCharacterPacket --> CharacterTrait
  ServerboundCharacterPacket --> StarterItem
  ServerboundCharacterPacket --> Susu609Mod
  ServerboundEventChoicePacket --> ClientboundEventResultPacket
  ServerboundEventChoicePacket --> EventPropEntity
  ServerboundEventChoicePacket --> EventResolution
  ServerboundEventChoicePacket --> Susu609Mod
  ShopGameTests --> DungeonLayout
  ShopGameTests --> DungeonShop
  ShopGameTests --> MerchantEntity
  ShopGameTests --> ModEntitiesRegistry
  ShopGameTests --> ModItemsRegistry
  ShopGameTests --> PlayerRunes
  ShopGameTests --> RoomPreset
  ShopGameTests --> RoomTag
  ShopGameTests --> RuneItem
  ShopGameTests --> ShopPrices
  ShopGameTests --> ShopSellMenu
  ShopGameTests --> TorchBurn
  ShopGameTests --> WorldRandom
  ShopPrices --> ModItemsRegistry
  ShopPrices --> TorchBurn
  ShopSellMenu --> ModMenusRegistry
  ShopSellMenu --> ShopPrices
  ShopSellScreen --> ModMenusRegistry
  ShopSellScreen --> ShopPrices
  ShopSellScreen --> ShopSellMenu
  ShopSellScreen --> Susu609Mod
  StackingEffectGameTests --> ModMobEffectsRegistry
  StackingEffectGameTests --> StackingMobEffect
  StackingMobEffect --> ClientboundEffectStacksPacket
  StackingMobEffect --> Susu609Mod
  Susu609Mod --> ChestRewards
  Susu609Mod --> DynamicLights
  Susu609Mod --> ModAttributesRegistry
  Susu609Mod --> ModBlockEntitiesRegistry
  Susu609Mod --> ModBlocksRegistry
  Susu609Mod --> ModCreativeTabsRegistry
  Susu609Mod --> ModEntitiesRegistry
  Susu609Mod --> ModEntityRenderersRegistry
  Susu609Mod --> ModItemsRegistry
  Susu609Mod --> ModMenusRegistry
  Susu609Mod --> ModMobEffectsRegistry
  Susu609Mod --> ModParticlesRegistry
  TargetDummyEntity --> Susu609Mod
  TargetDummyModel --> Susu609Mod
  TargetDummyModel --> TargetDummyAnimation
  TargetDummyModel --> TargetDummyEntity
  TargetDummyRenderer --> FloatingDamageRenderer
  TargetDummyRenderer --> TargetDummyEntity
  TargetDummyRenderer --> TargetDummyModel
  TitleScreenHook --> ModTitleScreen
  TitleScreenHook --> Susu609Mod
  TorchBurn --> ModBlocksRegistry
  TorchBurn --> ModItemsRegistry
  TorchPickupHandler --> TorchBurn
  TraitWidget --> CharacterChoiceWidget
  TraitWidget --> CharacterTheme
  UnknownElixirEntity --> EventChoice
  UnknownElixirEntity --> EventPropEntity
  UnknownElixirEntity --> EventResult
  UnknownElixirEntity --> ModAttributesRegistry
  VoidSpawn --> Susu609Mod
  WikiEntityExporter --> GraveKnight
  WikiEntityExporter --> ModEntitiesRegistry
  WikiEntityExporter --> RoomMob
  WikiEntityExporter --> Susu609Mod
```

## Class theo package

### (gốc)

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `Susu609Mod` | class | 124 | ChestRewards, DynamicLights, ModAttributesRegistry, ModBlockEntitiesRegistry, ModBlocksRegistry, ModCreativeTabsRegistry, ModEntitiesRegistry, ModEntityRenderersRegistry, ModItemsRegistry, ModMenusRegistry, ModMobEffectsRegistry, ModParticlesRegistry | NetworkEvent, NetworkEvent.Context, TickEvent, TickEvent.Phase, TickEvent.ServerTickEvent |

### character

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `CharacterApply` | class | 135 | CharacterCreation, CharacterTrait, DerivedStatHandler, ModAttributesRegistry, StarterItem, Susu609Mod | - |
| `CharacterClass` | enum | 24 | - | - |
| `CharacterCreation` | class | 164 | CharacterClass, CharacterTrait, StarterItem | - |
| `CharacterTrait` | enum | 45 | - | - |
| `StarterItem` | enum | 38 | - | - |

### client

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `AttackSlow` | class | 69 | DungeonClientState, Susu609Mod | AttackEntityEvent, MovementInputUpdateEvent, TickEvent, TickEvent.ClientTickEvent, TickEvent.Phase |
| `DoorAutoWalk` | class | 136 | DungeonBuilder, DungeonClientState, DungeonLayout, Susu609Mod | MovementInputUpdateEvent |
| `PendingCharacter` | class | 43 | CharacterCreation, ServerboundCharacterPacket, Susu609Mod | ClientPlayerNetworkEvent, ClientPlayerNetworkEvent.LoggingIn |
| `RuneItemProperties` | class | 52 | ModItemsRegistry, RuneDefinition, RuneItem, RuneRegistry, Susu609Mod | FMLClientSetupEvent |

### client.animation.definitions

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `ChestAnimation` | class | 46 | - | - |
| `GateAnimation` | class | 14 | - | - |
| `TargetDummyAnimation` | class | 10 | - | - |

### client.effect

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `ClientEffectStacks` | class | 59 | - | - |

### client.gui

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `EventClientHandler` | class | 38 | ClientboundEventResultPacket, ClientboundOpenEventPacket, EventScreen | - |
| `MiniMapOverlay` | class | 198 | DungeonClientState, DungeonLayout, Susu609Mod | RenderGuiEvent, RenderGuiEvent.Post |
| `ResourceHudOverlay` | class | 217 | ClientboundResourcesPacket, DungeonClientState, Susu609Mod | BossEvent, BossEvent.BossBarColor, ClientPlayerNetworkEvent, ClientPlayerNetworkEvent.LoggingOut, RenderGuiEvent, RenderGuiEvent.Post, RenderGuiOverlayEvent, RenderGuiOverlayEvent.Pre |
| `RuneInventoryPanel` | class | 76 | ClientRuneState, ModItemsRegistry, RuneItem, Susu609Mod | ScreenEvent, ScreenEvent.Render |
| `ScreenUtil` | class | 16 | - | - |

### client.gui.screens

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `CharacterScreen` | class | 960 | CharacterClass, CharacterCreation, CharacterPreview, CharacterTheme, CharacterTrait, ItemSlotWidget, ScreenUtil, StarterItem, TraitWidget | - |
| `EventScreen` | class | 186 | EventChoiceView, EventResolution, ServerboundEventChoicePacket, Susu609Mod | - |
| `ModTitleScreen` | class | 492 | CharacterCreation, CharacterScreen, PendingCharacter, ScreenUtil, Susu609Mod, TitleScreenInterface | - |
| `ShopSellScreen` | class | 148 | ModMenusRegistry, ShopPrices, ShopSellMenu, Susu609Mod | FMLClientSetupEvent |
| `TitleScreenHook` | class | 24 | ModTitleScreen, Susu609Mod | ScreenEvent, ScreenEvent.Opening |
| `TitleScreenInterface` | interface | 13 | - | - |

### client.gui.widget.character

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `CharacterChoiceWidget` | class | 123 | CharacterTheme | - |
| `CharacterPreview` | class | 65 | - | - |
| `CharacterTheme` | class | 213 | - | - |
| `ItemSlotWidget` | class | 57 | CharacterChoiceWidget, CharacterTheme | - |
| `TraitWidget` | class | 54 | CharacterChoiceWidget, CharacterTheme | - |

### client.light

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `DynamicLightMath` | class | 95 | - | - |
| `DynamicLightRenderer` | interface | 14 | - | - |
| `DynamicLights` | class | 336 | BurnVisuals, ClientEffectStacks, DynamicLightMath, DynamicLightRenderer, ModMobEffectsRegistry, Susu609Mod | LevelEvent, LevelEvent.Unload, TickEvent, TickEvent.Phase, TickEvent.RenderTickEvent |

### client.model

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `ChestModel` | class | 156 | ChestAnimation, ChestVisual, Susu609Mod | - |
| `GateModel` | class | 76 | GateAnimation, GateEntity, Susu609Mod | - |
| `GraveKnightModel` | class | 24 | GraveKnight | - |
| `PedestalModel` | class | 47 | PedestalEntity, Susu609Mod | - |
| `TargetDummyModel` | class | 90 | Susu609Mod, TargetDummyAnimation, TargetDummyEntity | - |

### client.particle

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `BurnEffectVisuals` | class | 173 | BurnVisuals, ClientEffectStacks, ModMobEffectsRegistry, ModParticlesRegistry, Susu609Mod | ClientPlayerNetworkEvent, ClientPlayerNetworkEvent.LoggingOut, TickEvent, TickEvent.ClientTickEvent, TickEvent.Phase |
| `BurnParticle` | class | 166 | - | - |
| `BurnVisuals` | class | 125 | - | - |
| `ModParticleProviders` | class | 38 | BurnParticle, ModParticlesRegistry, Susu609Mod | RegisterParticleProvidersEvent |

### client.renderer.combat

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `FloatingDamageRenderer` | class | 109 | - | - |

### client.renderer.entity

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `ChestRenderer` | class | 89 | ChestModel, ChestVisual | - |
| `GateRenderer` | class | 46 | GateEntity, GateModel | - |
| `GraveKnightRenderer` | class | 27 | GraveKnight, GraveKnightModel | - |
| `MerchantRenderer` | class | 41 | MerchantEntity | - |
| `PedestalRenderer` | class | 42 | PedestalEntity, PedestalModel | - |
| `PropRenderer` | class | 40 | PropEntity | - |
| `SmallSpiderRenderer` | class | 31 | - | - |
| `TargetDummyRenderer` | class | 102 | FloatingDamageRenderer, TargetDummyEntity, TargetDummyModel | - |

### client.wiki

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `WikiEntityExporter` | class | 388 | GraveKnight, ModEntitiesRegistry, RoomMob, Susu609Mod | RegisterClientCommandsEvent, RenderGuiEvent, RenderGuiEvent.Post, TickEvent, TickEvent.ClientTickEvent, TickEvent.Phase |

### datagen

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `ModDataGenerators` | class | 30 | RuneTextureProvider, Susu609Mod | GatherDataEvent |
| `RuneDescriber` | class | 132 | RuneDefinition | - |
| `RuneSemanticAnalyzer` | class | 31 | RuneDefinition, RuneVisualSpec | - |
| `RuneTextureGenerator` | class | 1265 | Halo, RuneVisualSpec | - |
| `RuneTextureProvider` | class | 465 | Halo, RuneDefinition, RuneRegistry, RuneSemanticAnalyzer, RuneTextureGenerator, RuneVisualSpec, Susu609Mod | - |
| `RuneVisualSpec` | record | 44 | Halo, RuneEffectType, RuneMode | - |

### dungeon

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `ChestRewards` | class | 437 | ChestEntity, DungeonLayout, ModAttributesRegistry, ModEntitiesRegistry, RoomObstacles, Susu609Mod, WorldRandom | - |
| `DungeonArcherGoal` | class | 216 | - | - |
| `DungeonAutoBuild` | class | 54 | DungeonSavedData, DungeonService, Susu609Mod | PlayerEvent, PlayerEvent.PlayerLoggedInEvent, ServerStartedEvent |
| `DungeonBuilder` | class | 587 | ChestEntity, ChestRewards, DungeonEvents, DungeonLayout, DungeonParams, DungeonShop, GateEntity, MobPool, ModBlocksRegistry, ModEntitiesRegistry, PedestalEntity, PropEntity, RoomMob, RoomObstacles, RoomPreset, RoomTag, RuneDefinition, RuneRegistry, TorchBurn, WorldRandom | - |
| `DungeonClientState` | class | 38 | DungeonLayout, DungeonParams, WorldRandom | - |
| `DungeonCommand` | class | 60 | DungeonLayout, DungeonSavedData, DungeonService, DungeonSync, Susu609Mod | RegisterCommandsEvent |
| `DungeonEvents` | class | 67 | DungeonBuilder, DungeonLayout, EventPropEntity, EventType, JammedChestEntity, ModEntitiesRegistry, WorldRandom | - |
| `DungeonInspector` | class | 187 | DungeonBuilder, DungeonClientState, DungeonLayout, RoomPreset, Susu609Mod | RegisterGuiOverlaysEvent, RegisterKeyMappingsEvent, RenderLevelStageEvent, RenderLevelStageEvent.Stage, TickEvent, TickEvent.ClientTickEvent, TickEvent.Phase |
| `DungeonLayout` | class | 416 | DungeonParams, RoomPreset, WorldRandom | - |
| `DungeonParams` | record | 60 | DungeonLayout, RoomPreset | - |
| `DungeonPots` | class | 271 | DungeonBuilder, ModAttributesRegistry, PropEntity, RoomTag, Susu609Mod | BlockEvent, BlockEvent.BreakEvent, ExplosionEvent, ExplosionEvent.Detonate, LivingDropsEvent, LivingExperienceDropEvent |
| `DungeonSavedData` | class | 159 | RoomRewards, RoomState | - |
| `DungeonService` | class | 47 | DungeonBuilder, DungeonLayout, DungeonParams, DungeonSavedData, RoomState, WorldRandom | - |
| `DungeonShop` | class | 830 | DungeonLayout, MerchantEntity, ModEntitiesRegistry, ModItemsRegistry, PlayerRunes, RoomPreset, RuneDefinition, RuneDescriber, RuneItem, RuneRegistry, ShopPrices, Susu609Mod, WorldRandom | PlayerInteractEvent, PlayerInteractEvent.EntityInteract |
| `DungeonSync` | class | 55 | ClientboundDungeonSeedPacket, ClientboundVisitedRoomsPacket, DungeonSavedData, DungeonView, RoomState, Susu609Mod | PlayerEvent, PlayerEvent.PlayerLoggedInEvent |
| `DungeonView` | record | 55 | DungeonBuilder, DungeonLayout, DungeonSavedData, DungeonService | - |
| `EventType` | enum | 77 | EventPropEntity, ModEntitiesRegistry, WorldRandom | - |
| `MobPool` | enum | 87 | DungeonLayout, RoomMob | - |
| `RoomClear` | class | 41 | DungeonLayout, DungeonView, RoomCombat, RoomState, RoomTag, Susu609Mod | LivingDeathEvent |
| `RoomCombat` | class | 128 | DungeonBuilder, DungeonLayout, DungeonSync, DungeonView, GateEntity, RoomRewards, RoomState, RoomTag, RuneEffects | - |
| `RoomEntry` | class | 48 | DungeonBuilder, DungeonLayout, DungeonView, RoomCombat, RoomRewards, RoomState, Susu609Mod | TickEvent, TickEvent.Phase, TickEvent.PlayerTickEvent |
| `RoomMob` | enum | 232 | DerivedStatHandler, DungeonArcherGoal, GraveKnight, MobAccessor, ModEntitiesRegistry, MonsterStats, Susu609Mod | - |
| `RoomObstacles` | class | 390 | DungeonLayout, RoomPreset, WorldRandom | - |
| `RoomPreset` | enum | 40 | - | - |
| `RoomRewards` | class | 554 | ChestEntity, ChestRewards, DungeonBuilder, DungeonLayout, DungeonSavedData, DungeonView, ModAttributesRegistry, RoomPreset, Susu609Mod, WorldRandom | - |
| `RoomState` | enum | 4 | - | - |
| `RoomTag` | class | 52 | DungeonLayout | - |
| `ShopPrices` | class | 232 | ModItemsRegistry, TorchBurn | - |

### effect

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `StackingMobEffect` | class | 251 | ClientboundEffectStacksPacket, Susu609Mod | LivingEvent, LivingEvent.LivingTickEvent, MobEffectEvent, MobEffectEvent.Added, MobEffectEvent.Applicable, MobEffectEvent.Remove, PlayerEvent, PlayerEvent.StartTracking |

### event

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `BowHandler` | class | 42 | ModAttributesRegistry, Susu609Mod | ArrowLooseEvent |
| `CombatEvent` | class | 238 | CombatDamage, DungeonView, EntityResources, GraveKnight, ModMobEffectsRegistry, RuneEffects, StackingMobEffect, TorchBurn | AttackEntityEvent, CombatEvent, CriticalHitEvent, LivingDamageEvent, LivingKnockBackEvent |
| `DerivedStatHandler` | class | 83 | ModAttributesRegistry, Susu609Mod | EntityJoinLevelEvent |
| `OnEntityTeleport` | class | 36 | DungeonBuilder, DungeonLayout, DungeonView, RoomTag, Susu609Mod | EntityTeleportEvent, EntityTeleportEvent.EnderEntity |
| `OnPlayerEventBreakSpeedEvent` | class | 30 | DungeonPots | BlockEvent, BlockEvent.BreakEvent, OnPlayerEventBreakSpeedEvent, PlayerEvent, PlayerEvent.BreakSpeed |
| `ResourceHandler` | class | 61 | ClientboundResourcesPacket, DungeonView, EntityResources, ModAttributesRegistry, Susu609Mod | LivingEvent, LivingEvent.LivingTickEvent |
| `TorchPickupHandler` | class | 67 | TorchBurn | PlayerInteractEvent, PlayerInteractEvent.RightClickBlock, TickEvent, TickEvent.Phase, TickEvent.PlayerTickEvent |

### gametest

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `ChestGameTests` | class | 367 | ChestEntity, ChestRewards, ModEntitiesRegistry, WorldRandom | - |
| `DoorCrossingGameTests` | class | 118 | DungeonBuilder, DungeonLayout | - |
| `DungeonMobGameTests` | class | 282 | CombatDamage, DungeonArcherGoal, ModAttributesRegistry, ModEntitiesRegistry, MonsterStats, RoomMob, RoomTag | - |
| `LootGameTests` | class | 372 | ModEntitiesRegistry, RoomMob | - |
| `MeleeRhythmGameTests` | class | 188 | PacedMelee, RoomMob, RoomTag | - |
| `OnHitGameTests` | class | 368 | ModItemsRegistry, ModMobEffectsRegistry, StackingMobEffect, TorchBurn | - |
| `PotGameTests` | class | 432 | DungeonBuilder, DungeonPots, ModItemsRegistry, RoomTag | - |
| `PropPushGameTests` | class | 156 | GateEntity, ModEntitiesRegistry | - |
| `RoomRewardGameTests` | class | 621 | ChestEntity, ChestRewards, DungeonBuilder, DungeonLayout, DungeonParams, DungeonSavedData, ModEntitiesRegistry, RoomRewards, WorldRandom | - |
| `RuneEffectGameTests` | class | 688 | DerivedStatHandler, DungeonBuilder, DungeonLayout, DungeonSavedData, DungeonView, EntityResources, ModAttributesRegistry, PlayerRunes, RoomCombat, RoomState, RoomTag, RuneEffects, RuneRegistry | - |
| `RunePickupGameTests` | class | 175 | ModEntitiesRegistry, PedestalEntity, PlayerRunes, RuneDefinition, RuneRegistry | - |
| `ShopGameTests` | class | 480 | DungeonLayout, DungeonShop, MerchantEntity, ModEntitiesRegistry, ModItemsRegistry, PlayerRunes, RoomPreset, RoomTag, RuneItem, ShopPrices, ShopSellMenu, TorchBurn, WorldRandom | - |
| `StackingEffectGameTests` | class | 88 | ModMobEffectsRegistry, StackingMobEffect | - |

### init

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `ModAttributesRegistry` | class | 66 | MonsterStats, Susu609Mod | EntityAttributeModificationEvent |
| `ModBlockEntitiesRegistry` | class | 16 | Susu609Mod | - |
| `ModBlocksRegistry` | class | 49 | ModUnlitTorchBlock, ModUnlitWallTorchBlock, Susu609Mod | - |
| `ModCreativeTabsRegistry` | class | 31 | ModItemsRegistry, Susu609Mod | - |
| `ModEntitiesRegistry` | class | 134 | AncientShrineEntity, ChestEntity, GateEntity, GraveKnight, JammedChestEntity, MerchantEntity, PedestalEntity, Susu609Mod, TargetDummyEntity, UnknownElixirEntity | EntityAttributeCreationEvent |
| `ModEntityRenderersRegistry` | class | 90 | ChestModel, ChestRenderer, GateModel, GateRenderer, GraveKnightRenderer, MerchantRenderer, ModEntitiesRegistry, PedestalModel, PedestalRenderer, PropRenderer, SmallSpiderRenderer, TargetDummyModel, TargetDummyRenderer | EntityRenderersEvent, EntityRenderersEvent.RegisterLayerDefinitions, EntityRenderersEvent.RegisterRenderers |
| `ModItemsRegistry` | class | 49 | ModBlocksRegistry, RuneItem, Susu609Mod | BuildCreativeModeTabContentsEvent |
| `ModMenusRegistry` | class | 33 | ShopSellMenu, Susu609Mod | - |
| `ModMobEffectsRegistry` | class | 66 | BurnVisuals, ModParticlesRegistry, StackingMobEffect, Susu609Mod | - |
| `ModParticlesRegistry` | class | 50 | Susu609Mod | - |

### mixin

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `MobAccessor` | interface | 19 | - | - |
| `ModAbstractSkeleton` | class | 86 | DungeonArcherGoal | - |
| `ModAttributeMap` | class | 76 | DerivedStatHandler, ModAttributesRegistry, RuneEffects, Susu609Mod | - |
| `ModBlockBehaviour` | class | 46 | ModBlocksRegistry, TorchBurn | - |
| `ModBlockItem` | class | 54 | TorchBurn | - |
| `ModBushBlock` | class | 34 | DungeonPots | - |
| `ModEnderMan` | class | 124 | RoomTag | EntityTeleportEvent, EntityTeleportEvent.EnderEntity |
| `ModEntityRenderDispatcher` | class | 147 | BurnVisuals, ClientEffectStacks, ModMobEffectsRegistry | - |
| `ModEntityRenderer` | class | 44 | DynamicLights | - |
| `ModItem` | class | 66 | TorchBurn | - |
| `ModItemStack` | class | 31 | TorchBurn | - |
| `ModLevelRenderer` | class | 61 | DynamicLightRenderer, DynamicLights | - |
| `ModMeleeAttackGoal` | class | 253 | Charger, PacedMelee, RoomTag | - |
| `ModMob` | class | 25 | CombatDamage | - |
| `ModMushroomBlock` | class | 52 | DungeonPots | - |
| `ModPlayer` | class | 25 | CombatDamage | - |
| `ModSlime` | class | 105 | CombatDamage, DerivedStatHandler, DungeonPots, RoomMob, RoomTag | - |
| `ModSpider` | class | 44 | RoomTag | - |
| `ModSpiderAttackGoal` | class | 33 | RoomTag | - |
| `ModSpiderTargetGoal` | class | 33 | RoomTag | - |

### network

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `ClientboundDungeonSeedPacket` | class | 44 | DungeonClientState, Susu609Mod | FMLCommonSetupEvent, NetworkEvent, NetworkEvent.Context |
| `ClientboundEffectStacksPacket` | record | 66 | ClientEffectStacks, Susu609Mod | FMLCommonSetupEvent, NetworkEvent, NetworkEvent.Context |
| `ClientboundEventResultPacket` | record | 79 | EventClientHandler, EventResolution, Susu609Mod | FMLCommonSetupEvent, NetworkEvent, NetworkEvent.Context |
| `ClientboundOpenEventPacket` | record | 113 | EventChoiceView, EventClientHandler, Susu609Mod | FMLCommonSetupEvent, NetworkEvent, NetworkEvent.Context |
| `ClientboundResourcesPacket` | record | 79 | Susu609Mod | FMLCommonSetupEvent, NetworkEvent, NetworkEvent.Context |
| `ClientboundRuneListPacket` | class | 63 | ClientRuneState, Susu609Mod | FMLCommonSetupEvent, NetworkEvent, NetworkEvent.Context |
| `ClientboundVisitedRoomsPacket` | class | 39 | DungeonClientState, Susu609Mod | FMLCommonSetupEvent, NetworkEvent, NetworkEvent.Context |
| `EventChoiceView` | record | 7 | - | - |
| `ServerboundCharacterPacket` | class | 141 | CharacterApply, CharacterClass, CharacterCreation, CharacterTrait, StarterItem, Susu609Mod | FMLCommonSetupEvent, NetworkEvent, NetworkEvent.Context |
| `ServerboundEventChoicePacket` | record | 105 | ClientboundEventResultPacket, EventPropEntity, EventResolution, Susu609Mod | FMLCommonSetupEvent, NetworkEvent, NetworkEvent.Context |

### rune

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `ClientRuneState` | class | 16 | - | - |
| `Halo` | enum | 12 | - | - |
| `PlayerRunes` | class | 271 | ClientboundRuneListPacket, DungeonView, RuneDefinition, RuneEffects, RuneRegistry, Susu609Mod | PlayerEvent, PlayerEvent.Clone, PlayerEvent.PlayerChangedDimensionEvent, PlayerEvent.PlayerLoggedInEvent, PlayerEvent.PlayerRespawnEvent |
| `RuneDefinition` | record | 283 | RuneEffectType, RuneMode | - |
| `RuneEffectType` | enum | 44 | Halo | - |
| `RuneEffects` | class | 742 | DerivedStatHandler, DungeonLayout, DungeonView, ModAttributesRegistry, PlayerRunes, RoomState, RoomTag, RuneDefinition, RuneEffectType, RuneMode, Susu609Mod | LivingDeathEvent, LivingHurtEvent, PlayerEvent, PlayerEvent.PlayerChangedDimensionEvent, PlayerEvent.PlayerLoggedInEvent, PlayerEvent.PlayerLoggedOutEvent, PlayerEvent.PlayerRespawnEvent |
| `RuneMode` | enum | 60 | - | - |
| `RuneRegistry` | class | 143 | RuneDefinition, RuneEffectType | - |

### stat

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `EntityResources` | class | 180 | ModAttributesRegistry, RuneEffectType, RuneEffects | - |
| `MonsterStats` | enum | 131 | ModAttributesRegistry, ModEntitiesRegistry | - |

### util

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `LogUtil` | class | 36 | - | - |

### world

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `VoidSpawn` | class | 38 | Susu609Mod | LevelEvent, LevelEvent.CreateSpawnPosition |
| `WorldRandom` | class | 68 | - | - |

### world.combat

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `CombatDamage` | class | 79 | ModAttributesRegistry | - |

### world.entity

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `GraveKnight` | class | 197 | Charger, DashGoal, DashSettings, RoomMob | BossEvent, BossEvent.BossBarColor, BossEvent.BossBarOverlay, ServerBossEvent |
| `MerchantEntity` | class | 122 | ShopSellMenu | - |
| `TargetDummyEntity` | class | 174 | Susu609Mod | LivingDamageEvent |

### world.entity.ai

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `Charger` | interface | 15 | - | - |
| `DashGoal` | class | 168 | Charger, DashSettings | - |
| `DashSettings` | record | 15 | - | SoundEvent |
| `PacedMelee` | interface | 18 | - | - |

### world.inventory

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `ShopSellMenu` | class | 223 | ModMenusRegistry, ShopPrices | - |

### world.item

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `RuneItem` | class | 78 | RuneDefinition, RuneDescriber, RuneRegistry, Susu609Mod | - |

### world.level.block.entity

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `ChestEntity` | class | 314 | ChestRewards, ChestVisual, PropEntity | - |
| `ChestVisual` | interface | 10 | - | - |
| `GateEntity` | class | 131 | PropEntity | - |
| `PedestalEntity` | class | 205 | ModItemsRegistry, PlayerRunes, PropEntity, RuneItem | - |
| `PropEntity` | class | 152 | - | - |
| `RunePickupHandler` | class | 74 | PedestalEntity, Susu609Mod | AttackEntityEvent, PlayerInteractEvent, PlayerInteractEvent.EntityInteract |

### world.level.block.entity.event

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `AncientShrineEntity` | class | 77 | EventChoice, EventPropEntity, EventResult, ModAttributesRegistry | - |
| `EventChoice` | record | 28 | - | - |
| `EventPropEntity` | class | 275 | ClientboundOpenEventPacket, EventChoice, EventChoiceView, EventResolution, EventResult, PropEntity, Susu609Mod, WorldRandom | - |
| `EventResolution` | enum | 13 | - | - |
| `EventResult` | enum | 6 | - | - |
| `JammedChestEntity` | class | 360 | ChestEntity, ChestRewards, ChestVisual, EventChoice, EventPropEntity, EventResult, ModAttributesRegistry | - |
| `UnknownElixirEntity` | class | 78 | EventChoice, EventPropEntity, EventResult, ModAttributesRegistry | - |

### world.torch

| Class | Loại | Dòng | Dùng tới | Event Forge |
|---|---|---|---|---|
| `ModUnlitTorchBlock` | class | 22 | - | - |
| `ModUnlitWallTorchBlock` | class | 22 | - | - |
| `TorchBurn` | class | 397 | ModBlocksRegistry, ModItemsRegistry | - |

## Tài nguyên

- `META-INF/mods.toml`
- `assets/susu609/blockstates/torch_off.json`
- `assets/susu609/blockstates/wall_torch_off.json`
- `assets/susu609/lang/en_us.json`
- `assets/susu609/lang/vi_vn.json`
- `assets/susu609/models/block/torch_off.json`
- `assets/susu609/models/block/wall_torch_off.json`
- `assets/susu609/models/item/torch.json`
- `assets/susu609/models/item/torch_off.json`
- `assets/susu609/particles/burn_ash.json`
- `assets/susu609/particles/burn_ember.json`
- `assets/susu609/particles/burn_spark.json`
- `assets/susu609/sounds.json`
- `assets/susu609/textures/block/torch_off.png`
- `assets/susu609/textures/entity/clawd_agent.png`
- `assets/susu609/textures/gui/character/panel.png`
- `assets/susu609/textures/gui/title/mod_title.png`
- `assets/susu609/textures/map/minimap_icons.png`
- `assets/susu609/textures/particle/burn_ash.png`
- `assets/susu609/textures/particle/burn_spark.png`
- `data/susu609/loot_tables/blocks/torch_dim.json`
- `data/susu609/loot_tables/blocks/torch_off.json`
- `data/susu609/loot_tables/blocks/wall_torch_dim.json`
- `data/susu609/loot_tables/blocks/wall_torch_off.json`
- `data/susu609/loot_tables/entities/dungeon/creeper.json`
- `data/susu609/loot_tables/entities/dungeon/skeleton.json`
- `data/susu609/loot_tables/entities/dungeon/slime.json`
- `data/susu609/loot_tables/entities/dungeon/small_spider.json`
- `data/susu609/loot_tables/entities/dungeon/zombie.json`
- `data/susu609/loot_tables/gameplay/chest/currency.json`
- `data/susu609/loot_tables/gameplay/chest/food.json`
- `data/susu609/loot_tables/gameplay/chest/recovery.json`
- `data/susu609/loot_tables/gameplay/chest/weapon.json`
- `data/susu609/loot_tables/gameplay/dungeon_chest.json`
- `data/susu609/loot_tables/gameplay/dungeon_pot.json`
- `data/susu609/loot_tables/gameplay/pot/currency.json`
- `data/susu609/loot_tables/gameplay/pot/material.json`
- `data/susu609/loot_tables/gameplay/pot/recovery.json`
- `data/susu609/structures/empty.nbt`
- `data/susu609/worldgen/world_preset/void.json`
- `pack.mcmeta`
- `susu609.mixins.json`
