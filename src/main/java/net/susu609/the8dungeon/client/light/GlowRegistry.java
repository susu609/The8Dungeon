package net.susu609.the8dungeon.client.light;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ResourceLocationException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.susu609.the8dungeon.Susu609Mod;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Which part of a block or item glows, and
 * in which color:
 * assets/susu609/visual_lights.json.
 * A resource pack can hold the same file to
 * add or replace entries, F3+T reads it again.
 * Client thread only.
 */
public final class GlowRegistry {
    private static final ResourceLocation FILE =
            ResourceLocation.fromNamespaceAndPath(
                    Susu609Mod.MODID,
                    "visual_lights.json");
    private static final AABB WHOLE =
            new AABB(0, 0, 0, 1, 1, 1);
    private static final Vec3 WHITE =
            new Vec3(1, 1, 1);
    private static final int MAX_LIGHT = 15;

    /**
     * By the key in the file, so a resource
     * pack replaces the entry of the mod.
     */
    private static final Map<String, BlockRule>
            BLOCKS = new LinkedHashMap<>();
    private static final Map<Item, Glow> ITEMS =
            new HashMap<>();
    /**
     * Answers of blockGlow, a scan asks for
     * the same few states again and again.
     */
    private static final Map<BlockState, Glow>
            STATES = new IdentityHashMap<>();

    private GlowRegistry() {
    }

    public static void load(
            ResourceManager resources) {
        BLOCKS.clear();
        ITEMS.clear();
        STATES.clear();
        for (Resource resource :
                resources.getResourceStack(
                FILE)) {
            try (Reader reader =
                         resource.openAsReader()) {
                JsonObject root =
                        GsonHelper.parse(
                                reader);
                GsonHelper.getAsJsonObject(root,
                                "blocks",
                                new JsonObject())
                        .entrySet()
                        .forEach(entry -> add(
                                entry,
                                GlowRegistry::addBlock));
                GsonHelper.getAsJsonObject(root,
                                "items",
                                new JsonObject())
                        .entrySet()
                        .forEach(entry -> add(
                                entry,
                                GlowRegistry::addItem));
            } catch (IOException |
                     JsonParseException error) {
                Susu609Mod.LOGGER.error(
                        "Cannot read {} of {}",
                        FILE,
                        resource.sourcePackId(),
                        error);
            }
        }
    }

    /**
     * For a block that gives light. One that
     * is not in the file glows as a whole.
     */
    public static Glow blockGlow(
            BlockState state, BlockGetter level,
            BlockPos pos, int light) {
        Glow known = STATES.get(state);
        if (known != null) return known;
        BlockRule best = null;
        for (BlockRule rule : BLOCKS.values()) {
            if (rule.matches(state) &&
                    (best == null ||
                            rule.properties.size() >=
                                    best.properties.size()))
                best = rule;
        }
        VoxelShape shape =
                state.getShape(level, pos);
        Glow glow = best != null ?
                turned(best.glow, state)
                : new Glow(
                shape.isEmpty() ? WHOLE :
                        shape.bounds(), WHITE,
                (float) light / MAX_LIGHT, 0);
        STATES.put(state, glow);
        return glow;
    }

    /**
     * One that is not in the file glows as a
     * whole; ask only for items that give
     * light.
     */
    public static Glow itemGlow(
            ItemStack stack) {
        return ITEMS.getOrDefault(
                stack.getItem(),
                new Glow(WHOLE, WHITE, 1F, 0));
    }

    /**
     * One bad entry, or one of a mod that is
     * not installed, must not cost the others.
     */
    private static void add(
            Map.Entry<String, JsonElement> entry,
            Adder adder) {
        try {
            adder.add(entry.getKey(),
                    glow(GsonHelper.convertToJsonObject(
                            entry.getValue(),
                            entry.getKey())));
        } catch (CommandSyntaxException |
                 JsonParseException |
                 IllegalArgumentException |
                 ResourceLocationException error) {
            Susu609Mod.LOGGER.warn(
                    "Skipped {} in {}: {}",
                    entry.getKey(), FILE,
                    error.getMessage());
        }
    }

    private static void addBlock(String key,
                                 Glow glow)
            throws CommandSyntaxException {
        BlockStateParser.BlockResult parsed =
                BlockStateParser.parseForBlock(
                        BuiltInRegistries.BLOCK.asLookup(),
                        key, false);
        BLOCKS.put(key, new BlockRule(
                parsed.blockState(),
                parsed.properties(), glow));
    }

    private static void addItem(String key,
                                Glow glow) {
        ITEMS.put(
                BuiltInRegistries.ITEM.getOptional(
                                ResourceLocation.tryParse(
                                        key))
                        .orElseThrow(
                                () -> new IllegalArgumentException(
                                        "unknown item")),
                glow);
    }

    private static Glow glow(JsonObject json) {
        Vec3 color = Vec3.fromRGB24(
                Integer.decode(
                        GsonHelper.getAsString(
                                json, "color",
                                "#FFFFFF")));
        return new Glow(json.has("box") ?
                box(GsonHelper.getAsJsonArray(
                        json, "box")) : WHOLE,
                color,
                GsonHelper.getAsFloat(json,
                        "strength", 1F),
                GsonHelper.getAsInt(json,
                        "light", 0));
    }

    /**
     * Written like in a block model: x, y, z
     * from and x, y, z to, 0..16.
     */
    private static AABB box(JsonArray json) {
        if (json.size() != 6)
            throw new JsonParseException(
                    "box needs 6 numbers");
        double[] sides = new double[6];
        for (int i = 0; i < sides.length; i++)
            sides[i] =
                    json.get(i).getAsDouble() /
                            16;
        return new AABB(sides[0], sides[1],
                sides[2], sides[3], sides[4],
                sides[5]);
    }

    /**
     * The file describes a block that faces
     * north.
     */
    private static Glow turned(Glow glow,
                               BlockState state) {
        if (!state.hasProperty(
                BlockStateProperties.HORIZONTAL_FACING))
            return glow;
        AABB box = glow.box;
        Direction facing = state.getValue(
                BlockStateProperties.HORIZONTAL_FACING);
        for (Direction at = Direction.NORTH;
             at != facing;
             at = at.getClockWise()) {
            box = new AABB(1 - box.maxZ,
                    box.minY, box.minX,
                    1 - box.minZ, box.maxY,
                    box.maxX);
        }
        return new Glow(box, glow.color,
                glow.strength, glow.light);
    }

    private interface Adder {
        void add(String key, Glow glow)
                throws CommandSyntaxException;
    }

    /**
     * @param box      the glowing part, 0..1
     *                inside the block or the
     *                item model
     * @param color    0..1, multiplies the
     *                 pixels in the box
     * @param strength of the glow, 1 = normal
     * @param light    level this item shines
     *                with, 0 = as its block
     */
    public record Glow(AABB box, Vec3 color,
                       float strength,
                       int light) {
    }

    private record BlockRule(BlockState state,
                             Map<Property<?>,
                                     Comparable<?>> properties,
                             Glow glow) {
        private boolean matches(
                BlockState other) {
            return other.is(state.getBlock())
                    &&
                    properties.keySet().stream()
                            .allMatch(
                                    property -> other.getValue(
                                                    property)
                                            .equals(state.getValue(
                                                    property)));
        }
    }
}
