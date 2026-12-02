package net.susu609.the8dungeon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkEvent;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.character.*;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        bus = Mod.EventBusSubscriber.Bus.MOD
)
public class ServerboundCharacterPacket {

    private final CharacterClass characterClass;
    private final Set<StarterItem> items;
    private final Set<CharacterTrait> traits;

    public ServerboundCharacterPacket(
            CharacterCreation creation
    ) {
        this.characterClass = creation.getSelectedClass();
        this.items = creation.getSelectedItems();
        this.traits = creation.getSelectedTraits();
    }

    public ServerboundCharacterPacket(FriendlyByteBuf buf) {

        characterClass = CharacterClass.byId(
                buf.readUtf(32)
        );

        if (characterClass == null) {
            throw new IllegalArgumentException(
                    "Unknown character class"
            );
        }

        items = readSelections(
                buf,
                StarterItem.class,
                StarterItem::byId
        );

        traits = readSelections(
                buf,
                CharacterTrait.class,
                CharacterTrait::byId
        );
    }

    public static void encode(
            ServerboundCharacterPacket p,
            FriendlyByteBuf buf
    ) {
        buf.writeUtf(p.characterClass.id, 32);

        buf.writeVarInt(p.items.size());

        for (StarterItem item : p.items) {
            buf.writeUtf(item.id, 32);
        }

        buf.writeVarInt(p.traits.size());

        for (CharacterTrait trait : p.traits) {
            buf.writeUtf(trait.id, 32);
        }
    }

    private static <E extends Enum<E>> Set<E> readSelections(
            FriendlyByteBuf buf,
            Class<E> type,
            Function<String, E> resolver
    ) {
        int count = buf.readVarInt();

        if (count < 0 || count > type.getEnumConstants().length) {
            throw new IllegalArgumentException(
                    "Invalid selection count"
            );
        }

        Set<E> result = EnumSet.noneOf(type);

        for (int i = 0; i < count; i++) {
            E value = resolver.apply(buf.readUtf(32));

            if (value == null || !result.add(value)) {
                throw new IllegalArgumentException(
                        "Invalid or duplicate selection"
                );
            }
        }

        return Set.copyOf(result);
    }

    public static void handle(
            ServerboundCharacterPacket p,
            Supplier<NetworkEvent.Context> sup
    ) {
        NetworkEvent.Context ctx = sup.get();

        ctx.enqueueWork(() -> {

            CharacterCreation creation =
                    CharacterCreation.fromSelections(
                            p.characterClass,
                            p.items,
                            p.traits
                    );

            CharacterApply.apply(
                    ctx.getSender(),
                    creation
            );
        });

        ctx.setPacketHandled(true);
    }

    @SubscribeEvent
    public static void registerMessage(
            FMLCommonSetupEvent event
    ) {
        Susu609Mod.addNetworkMessage(
                ServerboundCharacterPacket.class,
                ServerboundCharacterPacket::encode,
                ServerboundCharacterPacket::new,
                ServerboundCharacterPacket::handle
        );
    }
}