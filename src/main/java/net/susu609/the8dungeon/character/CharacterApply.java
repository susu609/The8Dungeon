package net.susu609.the8dungeon.character;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.event.DerivedStatHandler;
import net.susu609.the8dungeon.init.ModAttributesRegistry;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class CharacterApply {

    public static void apply(
            ServerPlayer player,
            CharacterCreation creation
    ) {
        if (player == null || creation == null) return;

        if (!creation.isValid()) {
            Susu609Mod.LOGGER.warn(
                    "Rejected invalid character from {}",
                    player.getScoreboardName()
            );
            return;
        }

        CompoundTag data = persisted(player);

        if (data.contains("class")) return;

        data.putString(
                "class",
                creation.getSelectedClass().id
        );

        CompoundTag traits = new CompoundTag();

        for (CharacterTrait trait : creation.getSelectedTraits()) {
            traits.putBoolean(trait.id, true);
        }

        data.put("traits", traits);

        restoreTraits(player);

        DerivedStatHandler.updateDerivedStats(player);

        player.setHealth(player.getMaxHealth());

        giveStarterItems(player, creation);
    }

    private static void giveStarterItems(
            ServerPlayer player,
            CharacterCreation creation
    ) {
        for (StarterItem item : creation.getSelectedItems()) {

            ItemStack stack = item.createStack();

            player.getInventory().add(stack);

            if (!stack.isEmpty()) {
                player.drop(stack, false);
            }
        }
    }

    private static Attribute getTraitAttribute(
            CharacterTrait trait
    ) {
        return switch (trait) {
            case STRONG, WEAK -> ModAttributesRegistry.STR.get();

            case HEALTHY, FRAIL -> ModAttributesRegistry.CON.get();

            case LUCKY, UNLUCKY -> ModAttributesRegistry.LCK.get();

            case QUICK, SLOW -> ModAttributesRegistry.SPD.get();
        };
    }

    public static void restoreTraits(ServerPlayer player) {

        CompoundTag traits =
                persisted(player).getCompound("traits");

        for (CharacterTrait trait : CharacterTrait.values()) {

            if (!traits.getBoolean(trait.id)) continue;

            AttributeInstance instance =
                    player.getAttribute(getTraitAttribute(trait));

            if (instance == null) continue;

            String key = "susu609:trait/" + trait.id;

            UUID uuid = UUID.nameUUIDFromBytes(
                    key.getBytes(StandardCharsets.UTF_8)
            );

            if (instance.getModifier(uuid) != null) continue;

            instance.addPermanentModifier(
                    new AttributeModifier(
                            uuid,
                            key,
                            trait.isPositive() ? 1.0D : -1.0D,
                            AttributeModifier.Operation.ADDITION
                    )
            );
        }
    }

    static CompoundTag persisted(ServerPlayer player) {

        CompoundTag root = player.getPersistentData();

        if (!root.contains(Player.PERSISTED_NBT_TAG)) {
            root.put(
                    Player.PERSISTED_NBT_TAG,
                    new CompoundTag()
            );
        }

        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }
}