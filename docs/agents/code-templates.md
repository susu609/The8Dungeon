# Code templates

How to write Java for this mod so that every class has the same shape, and
opens in the Blockly tool (`tools/blockly-forge`) as readable blocks. Read this
before writing or changing Java. The rules in [AGENTS.md](../../AGENTS.md)
still apply: these templates do not approve new classes or new architecture.

## The shape

```
class  >  events (thin)  >  functions (one job each)
```

1. **Class**: one top-level class per file, about one subject. Split by
   subject, not by size: `DungeonShop` builds the room, `ShopOffers` holds what
   is sold, `ShopPurchase` sells it.
2. **Event**: checks who and where, returns early, then calls functions. No
   rules or numbers in it.
3. **Function**: does one thing its name says. Constants go at the top of the
   class with a name.

```java
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class ExampleHandler {
    private static final float HEAL = 2F;

    private ExampleHandler() {
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        if (!DungeonView.isPlaying(player)) return;
        healKiller(player);
    }

    private static void healKiller(ServerPlayer player) {
        player.heal(HEAL);
    }
}
```

## Before writing

1. Look for a class that already has this subject, and add an event or a
   function there. A new class needs a subject of its own.
2. Only then start one from a template, not from memory:

```
node tools/blockly-forge/template.js list
node tools/blockly-forge/template.js new Packet ServerboundExamplePacket
node tools/blockly-forge/template.js new Event ExampleHandler event event=net.minecraftforge.event.entity.living.LivingDeathEvent
```

`new` prints the class and the steps in other files. It writes nothing. Do all
the steps: a class without them compiles but does nothing, or crashes.

Without Node, read the kind in `tools/blockly-forge/templates.js`, or copy the
shape of the example below. Paths are inside `net.susu609.the8dungeon`.

| Kind       | Package                             | Example to follow                      | Also needed                                                                                                     |
|------------|-------------------------------------|----------------------------------------|-----------------------------------------------------------------------------------------------------------------|
| Event      | the subject's package, else `event` | `rune/RuneEffects`                     | nothing, the annotation registers it                                                                            |
| Registry   | `init`                              | `init/ModItemsRegistry`                | `register(bus)` in the `Susu609Mod` constructor                                                                 |
| Packet     | `network`                           | `network/ServerboundEventChoicePacket` | an entry in `ModPacketsRegistry`, raise `PROTOCOL_VERSION`                                                      |
| Saved data | the subject's package               | `dungeon/DungeonSavedData`             | `setDirty()` after every change                                                                                 |
| Screen     | `client.gui.screens`                | `client/gui/screens/ShopSellScreen`    | title key in both lang files                                                                                    |
| Entity     | `world.entity`                      | `world/entity/GraveKnight`             | type and attributes in `ModEntitiesRegistry`, renderer in `ModEntityRenderersRegistry`, name in both lang files |
| Mixin      | `mixin`                             | `mixin/ModSpider`                      | an entry in `susu609.mixins.json`; ask for approval first                                                       |
| GameTest   | `gametest`                          | `gametest/MeleeCoverGameTests`         | nothing                                                                                                         |
| Class      | the subject's package               | `dungeon/ShopPrices`                   | nothing                                                                                                         |

## Rules

- An event method is `public static void on…(TheEvent event)` with
  `@SubscribeEvent`, in a class with `@Mod.EventBusSubscriber`. Mod bus events
  need `bus = Mod.EventBusSubscriber.Bus.MOD`, client events `value = Dist.CLIENT`.
- An event has at most 20 statements and a function at most 30. These are signs
  to split, not targets. Drawing code and algorithms may be longer when a split
  would only hide the order.
- Game rules run on the server. A packet from the client is only a request:
  check its values and the player's state.
- Resource names: `ResourceLocation.fromNamespaceAndPath(Susu609Mod.MODID, "path")`,
  never a `ResourceLocation` constructor.
- Text the player sees: `Component.translatable`, with the key in `en_us.json`
  and `vi_vn.json`.
- In a class that exists, keep the formatting of the lines you do not change.
  Do not reshape old code while doing something else.

## Before saying it is done

1. `node tools/blockly-forge/template.js check <changed files>`. It fails on
   nothing by itself: fix what is new, leave old findings alone and mention them.
2. `./gradlew compileJava`, then the GameTests of the subject; the whole
   `./gradlew runGameTestServer` once at the end.
3. Report the registration steps that were done, and what was not run.
