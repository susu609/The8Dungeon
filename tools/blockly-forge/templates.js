/*
 * The kinds of the New element dialog. Each one writes a class the way the
 * mod already does, and lists what must be added elsewhere to make it work.
 *
 * A kind: { label, hint, pkg, name, rule, fields, text, steps }
 *   pkg    package inside the mod; anywhere: true follows the open folder
 *   name   suggested class name, from the extra fields
 *   rule   [regex, message] the class name must match
 *   fields extra inputs: [id, label, default or { value: label }]
 *   text   (name, package, extra) -> Java
 *   steps  (name, package, extra, texts) -> what to add in other files:
 *          { file, code, note, imports, place, done }. With a place the page
 *          can add it itself (see insert); done(texts, lang) finds out if it
 *          is there already. texts: file name -> Java, of the needs list.
 */
(function (root) {
  const MOD = 'net.susu609.the8dungeon';
  const RES = 'src/main/resources/';
  const snake = (name) => name.replace(/([a-z\d])([A-Z])/g, '$1_$2')
    .replace(/([A-Z]+)([A-Z][a-z])/g, '$1_$2').toLowerCase();
  const words = (name) => snake(name).split('_')
    .map((w) => w[0].toUpperCase() + w.slice(1)).join(' ');
  const lang = (key, text) => ['en_us', 'vi_vn'].map((l) => ({
    file: RES + 'assets/susu609/lang/' + l + '.json',
    code: '"' + key + '": "' + text + '"',
    note: l === 'vi_vn' ? 'Write it in Vietnamese here.' : '',
    done: (_, keys) => !!keys && key in keys[l],
  }));

  // ---- adding a step to an existing class ----

  // Same length, with comments and strings blanked: safe to search in.
  const bare = (text) => text.replace(
    /\/\/[^\n]*|\/\*[^]*?\*\/|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'/g,
    (m) => m.replace(/[^\n]/g, ' '));
  const has = (text, regex) => !!text && regex.test(bare(text));

  function addImport(text, name) {
    const simple = name.slice(0, name.lastIndexOf('.'));
    if (new RegExp('^package ' + simple.replace(/\./g, '\\.') + ';', 'm').test(text) ||
      text.includes('import ' + name + ';') || text.includes('import ' + simple + '.*;')) return text;
    const all = [...text.matchAll(/^import (?!static )([\w.*]+);\n/gm)];
    const line = 'import ' + name + ';\n';
    if (!all.length) return text.replace(/^(package [^;]+;\n)/m, '$1\n' + line);
    const next = all.find((m) => m[1] > name && !/^javax?\./.test(m[1]));
    const last = all.filter((m) => !/^javax?\./.test(m[1])).at(-1) || all[0];
    const at = next ? next.index : last.index + last[0].length;
    return text.slice(0, at) + line + text.slice(at);
  }

  // place: { end: 'method' } at the end of its body, { before: regex } or
  // { after: regex } (the last match). null when that spot is not there.
  function insert(text, step) {
    const code = bare(text);
    const { end, before, after } = step.place;
    let at = -1;
    if (end) {
      const head = new RegExp('\\b' + end + '\\s*\\([^)]*\\)\\s*\\{').exec(code);
      let depth = 1;
      for (let i = head ? head.index + head[0].length : code.length; i < code.length; i++) {
        if (code[i] === '{') depth++;
        else if (code[i] === '}' && !--depth) { at = i; break; }
      }
    } else if (before) at = before.exec(code)?.index ?? -1;
    else {
      const m = [...code.matchAll(after)].at(-1);
      if (m) at = code.indexOf('\n', m.index + m[0].length) + 1 || -1;
    }
    if (at < 0) return null;
    at = code.lastIndexOf('\n', at - 1) + 1; // whole lines
    const by = ' '.repeat(end || after ? 8 : 4);
    const lines = step.code.split('\n').map((l) => by + l + '\n').join('');
    let out = text.slice(0, at) + lines + (before ? '\n' : '') + text.slice(at);
    for (const i of step.imports || []) out = addImport(out, i);
    return out;
  }

  // package, sorted imports (java.* last, like the mod) and the class.
  function java(pkg, imports, body) {
    const own = [...new Set(imports)].filter((i) =>
      i.slice(0, i.lastIndexOf('.')) !== pkg).sort();
    const late = (i) => /^javax?\./.test(i);
    const block = (list) => (list.length
      ? list.map((i) => 'import ' + i + ';\n').join('') + '\n' : '');
    return 'package ' + pkg + ';\n\n' + block(own.filter((i) => !late(i))) +
      block(own.filter(late)) + body.trim() + '\n';
  }

  // What a registry can hold: [label, type, its import, list, entry, imports].
  const REGISTRIES = {
    Sounds: ['SoundEvent', 'net.minecraft.sounds.SoundEvent', 'SOUND_EVENTS',
      `SoundEvent.createVariableRangeEvent(
                            ResourceLocation.fromNamespaceAndPath(
                                    Susu609Mod.MODID, "example"))`,
      ['net.minecraft.resources.ResourceLocation']],
    Potions: ['Potion', 'net.minecraft.world.item.alchemy.Potion', 'POTIONS',
      `new Potion(
                            new MobEffectInstance(MobEffects.REGENERATION, 200))`,
      ['net.minecraft.world.effect.MobEffectInstance',
        'net.minecraft.world.effect.MobEffects']],
    Enchantments: ['Enchantment',
      'net.minecraft.world.item.enchantment.Enchantment', 'ENCHANTMENTS',
      `new Enchantment(
                            Enchantment.Rarity.COMMON,
                            EnchantmentCategory.WEAPON,
                            new EquipmentSlot[]{EquipmentSlot.MAINHAND}) {
                    }`,
      ['net.minecraft.world.entity.EquipmentSlot',
        'net.minecraft.world.item.enchantment.EnchantmentCategory']],
    Items: ['Item', 'net.minecraft.world.item.Item', 'ITEMS',
      'new Item(new Item.Properties())', []],
    Blocks: ['Block', 'net.minecraft.world.level.block.Block', 'BLOCKS',
      'new Block(BlockBehaviour.Properties.copy(Blocks.STONE))',
      ['net.minecraft.world.level.block.Blocks',
        'net.minecraft.world.level.block.state.BlockBehaviour']],
  };

  const target = (o) => (o.target || '').trim();
  const simple = (o) => target(o).split('.').pop();

  const KINDS = {
    Event: {
      label: 'Event handler', hint: 'Listens to a Forge event',
      pkg: 'event', anywhere: true, name: () => 'NewHandler',
      text: null, // the page starts it from its own event blocks
      steps: () => [],
    },
    Registry: {
      label: 'Registry', hint: 'Sounds, items, blocks…',
      pkg: 'init', name: (o) => 'Mod' + o.holds + 'Registry',
      fields: [['holds', 'Holds',
        Object.fromEntries(Object.keys(REGISTRIES).map((k) => [k, k]))]],
      text(name, pkg, o) {
        const [type, path, list, entry, more] = REGISTRIES[o.holds];
        const all = o.holds.toUpperCase();
        return java(pkg, [path, ...more, MOD + '.Susu609Mod',
          'net.minecraftforge.eventbus.api.IEventBus',
          'net.minecraftforge.registries.DeferredRegister',
          'net.minecraftforge.registries.ForgeRegistries',
          'net.minecraftforge.registries.RegistryObject'], `
public final class ${name} {
    public static final DeferredRegister<${type}> ${all} =
            DeferredRegister.create(ForgeRegistries.${list}, Susu609Mod.MODID);

    public static final RegistryObject<${type}> EXAMPLE =
            ${all}.register("example",
                    () -> ${entry});

    private ${name}() {
    }

    public static void register(IEventBus bus) {
        ${all}.register(bus);
    }
}`);
      },
      needs: ['Susu609Mod'],
      steps: (name, pkg) => [{
        file: 'Susu609Mod.java',
        code: pkg + '.' + name + '.register(bus);',
        note: 'In the constructor, next to the other registries.',
        place: { after: /\w+Registry\s*\.register\(\s*bus\s*\);/g },
        done: (t) => has(t.Susu609Mod, new RegExp('\\b' + name + '\\s*\\.\\s*register\\(')),
      }],
    },
    Packet: {
      label: 'Packet', hint: 'Server ↔ client message', pkg: 'network',
      name: (o) => o.to + 'ExamplePacket',
      fields: [['to', 'Sent to',
        { Clientbound: 'The client', Serverbound: 'The server' }]],
      rule: [/^(Clientbound|Serverbound)\w*Packet$/,
        'Name it Clientbound…Packet or Serverbound…Packet'],
      text(name, pkg) {
        const up = name.startsWith('Serverbound');
        const work = up
          ? `        ServerPlayer player = ctx.getSender();
        ctx.enqueueWork(() -> {
            // Never trust the client: check the value first.
            if (player == null || packet.value < 0) return;
        });`
          : `        ctx.enqueueWork(() -> {
            // Runs on the client: use packet.value here.
        });`;
        return java(pkg, ['net.minecraft.network.FriendlyByteBuf',
          'net.minecraftforge.network.NetworkEvent',
          'java.util.function.Supplier',
          ...(up ? ['net.minecraft.server.level.ServerPlayer'] : [])], `
public class ${name} {
    public final int value;

    public ${name}(int value) {
        this.value = value;
    }

    public ${name}(FriendlyByteBuf buf) {
        this.value = buf.readVarInt();
    }

    public static void encode(${name} packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.value);
    }

    public static void handle(${name} packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
${work}
        ctx.setPacketHandled(true);
    }
}`);
      },
      needs: ['ModPacketsRegistry'],
      steps: (name, pkg) => [{
        file: 'ModPacketsRegistry.java',
        code: `Susu609Mod.addNetworkMessage(
        ${name}.class,
        ${name}::encode,
        ${name}::new,
        ${name}::handle,
        NetworkDirection.PLAY_TO_${name.startsWith('Serverbound') ? 'SERVER' : 'CLIENT'});`,
        note: 'In onCommonSetup, after the last packet.',
        imports: [pkg + '.' + name,
          'net.minecraftforge.network.NetworkDirection'],
        place: { end: 'onCommonSetup' },
        done: (t) => has(t.ModPacketsRegistry, new RegExp('\\b' + name + '::handle')),
      }, {
        file: 'Susu609Mod.java', code: 'PROTOCOL_VERSION',
        note: 'Raise the number: old clients do not know this packet.',
      }],
    },
    'Saved data': {
      label: 'Saved data', hint: 'Kept with the world',
      pkg: 'dungeon', anywhere: true, name: () => 'ExampleSavedData',
      text: (name, pkg) => java(pkg, ['net.minecraft.nbt.CompoundTag',
        'net.minecraft.server.level.ServerLevel',
        'net.minecraft.world.level.saveddata.SavedData',
        'org.jetbrains.annotations.NotNull'], `
public final class ${name} extends SavedData {
    private static final String NAME = "susu609_${snake(name.replace(/(Saved)?Data$/, '') || name)}";

    private int count;

    public static ${name} get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(${name}::load, ${name}::new, NAME);
    }

    public static ${name} load(CompoundTag tag) {
        ${name} data = new ${name}();
        data.count = tag.getInt("count");
        return data;
    }

    @Override
    public @NotNull CompoundTag save(CompoundTag tag) {
        tag.putInt("count", count);
        return tag;
    }

    public int count() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
        setDirty(); // without this the change is not written
    }
}`),
      steps: () => [],
    },
    Screen: {
      label: 'Screen', hint: 'A GUI for the client',
      pkg: 'client.gui.screens', name: () => 'ExampleScreen',
      rule: [/Screen$/, 'The name must end with Screen'],
      text: (name, pkg) => java(pkg, ['net.minecraft.client.gui.GuiGraphics',
        'net.minecraft.client.gui.components.Button',
        'net.minecraft.client.gui.screens.Screen',
        'net.minecraft.network.chat.CommonComponents',
        'net.minecraft.network.chat.Component',
        'org.jetbrains.annotations.NotNull'], `
public class ${name} extends Screen {

    public ${name}() {
        super(Component.translatable("gui.susu609.${snake(name.replace(/Screen$/, '') || name)}"));
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 - 50, height / 2 + 40, 100, 20)
                .build());
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 40, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}`),
      steps(name) {
        const id = name.replace(/Screen$/, '') || name;
        return lang('gui.susu609.' + snake(id), words(id));
      },
    },
    Entity: {
      label: 'Entity', hint: 'A mob', pkg: 'world.entity',
      name: () => 'ExampleMob',
      text: (name, pkg) => java(pkg, ['net.minecraft.world.entity.EntityType',
        'net.minecraft.world.entity.Mob',
        'net.minecraft.world.entity.PathfinderMob',
        'net.minecraft.world.entity.ai.attributes.AttributeSupplier',
        'net.minecraft.world.entity.ai.attributes.Attributes',
        'net.minecraft.world.entity.ai.goal.FloatGoal',
        'net.minecraft.world.entity.ai.goal.LookAtPlayerGoal',
        'net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal',
        'net.minecraft.world.entity.player.Player',
        'net.minecraft.world.level.Level'], `
public class ${name} extends PathfinderMob {

    public ${name}(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 8.0F));
    }
}`),
      needs: ['ModEntitiesRegistry', 'ModEntityRenderersRegistry'],
      steps(name, pkg, o, texts) {
        // An entity that is registered already has its own names there.
        const found = new RegExp('(\\w+)\\s*=\\s*ENTITIES\\s*\\.register\\(\\s*"(\\w+)"[^;]*?\\b' +
          name + '::new').exec(texts?.ModEntitiesRegistry || '');
        const id = found ? found[2] : snake(name.replace(/(.)Entity$/, '$1'));
        const all = found ? found[1] : id.toUpperCase();
        return [{
          file: 'ModEntitiesRegistry.java',
          code: `public static final RegistryObject<EntityType<${name}>> ${all} =
        ENTITIES.register("${id}",
                () -> Builder.of(${name}::new, MobCategory.CREATURE)
                        .sized(0.6F, 1.8F)
                        .build("${id}"));`,
          note: 'With the other entries. sized is the width and height of the hitbox.',
          imports: [pkg + '.' + name],
          place: { before: /^ *private ModEntitiesRegistry\(/m },
          done: () => !!found,
        }, {
          file: 'ModEntitiesRegistry.java',
          code: `event.put(${all}.get(), ${name}.createAttributes().build());`,
          note: 'In onAttributes, or the game crashes when the mob appears.',
          imports: [pkg + '.' + name],
          place: { end: 'onAttributes' },
          done: (t) => has(t.ModEntitiesRegistry, new RegExp('event\\s*\\.put\\(\\s*' + all + '\\s*\\.get\\(')),
        }, {
          file: 'ModEntityRenderersRegistry.java',
          code: `event.registerEntityRenderer(
        ModEntitiesRegistry.${all}.get(),
        NoopRenderer::new);`,
          note: 'In onRegisterRenderers. NoopRenderer draws nothing: replace it once there is a model.',
          imports: ['net.minecraft.client.renderer.entity.NoopRenderer'],
          place: { end: 'onRegisterRenderers' },
          done: (t) => has(t.ModEntityRenderersRegistry, new RegExp('ModEntitiesRegistry\\s*\\.' + all + '\\b')),
        }, ...lang('entity.susu609.' + id, words(id))];
      },
    },
    Mixin: {
      label: 'Mixin', hint: 'Changes vanilla code', pkg: 'mixin', fixed: true,
      name: (o) => 'Mod' + (simple(o) || 'Example'),
      fields: [['target', 'Changes class', 'net.minecraft.world.entity.monster.Zombie'],
        ['method', 'At the start of method', 'tick']],
      check(o) {
        if (!/^([a-z_]\w*\.)+[A-Z]\w*$/.test(target(o))) {
          return 'Write the class with its package, like net.minecraft.world.entity.Mob';
        }
        return /^[a-z_$][\w$]*$/.test(o.method.trim()) ? '' : 'Write only the name of the method';
      },
      text(name, pkg, o) {
        const method = o.method.trim();
        // A target with the mixin's own name cannot be imported.
        const same = simple(o) === name;
        return java(pkg, [...(same ? [] : [target(o)]),
          'org.spongepowered.asm.mixin.Mixin',
          'org.spongepowered.asm.mixin.injection.At',
          'org.spongepowered.asm.mixin.injection.Inject',
          'org.spongepowered.asm.mixin.injection.callback.CallbackInfo'], `
@Mixin(${same ? target(o) : simple(o)}.class)
public abstract class ${name} {

    // If the method returns a value, take CallbackInfoReturnable<Type> instead.
    @Inject(method = "${method}", at = @At("HEAD"), cancellable = true)
    private void susu609$${method}(CallbackInfo ci) {
        // ci.cancel() skips the vanilla code.
    }
}`);
      },
      steps(name, pkg, o) {
        const client = /^(net\.minecraft|com\.mojang\.blaze3d)\.client\.|^com\.mojang\.blaze3d\./.test(target(o));
        return [{
          file: RES + 'susu609.mixins.json',
          code: '"' + (pkg + '.' + name).slice((MOD + '.mixin.').length) + '"',
          note: 'In the ' + (client ? '"client"' : '"mixins"') + ' list, or it does nothing.',
        }];
      },
    },
    GameTest: {
      label: 'GameTest', hint: 'Automatic test', pkg: 'gametest',
      name: () => 'ExampleGameTests',
      text: (name, pkg) => java(pkg, ['net.minecraft.core.BlockPos',
        'net.minecraft.gametest.framework.GameTest',
        'net.minecraft.gametest.framework.GameTestHelper',
        'net.minecraft.world.level.block.Blocks',
        'net.minecraftforge.gametest.GameTestHolder',
        'net.minecraftforge.gametest.PrefixGameTestTemplate',
        MOD + '.Susu609Mod'], `
@GameTestHolder(Susu609Mod.MODID)
@PrefixGameTestTemplate(false)
public class ${name} {

    @GameTest(template = "empty")
    public static void ${name[0].toLowerCase() + name.slice(1).replace(/GameTests?$/, '')}Works(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 2, 1);
        h.setBlock(pos, Blocks.STONE);
        h.assertBlockPresent(Blocks.STONE, pos);
        h.succeed();
    }
}`),
      steps: () => [],
    },
    Class: {
      label: 'Empty class', hint: 'Start from nothing',
      pkg: '', anywhere: true, name: () => 'NewClass',
      text: (name, pkg) => java(pkg, [], `
public final class ${name} {

    private ${name}() {
    }

    public static void run() {
    }
}`),
      steps: () => [],
    },
  };

  const api = { KINDS, MOD, insert };
  if (typeof module !== 'undefined') module.exports = api;
  else root.Templates = api;
})(this);
