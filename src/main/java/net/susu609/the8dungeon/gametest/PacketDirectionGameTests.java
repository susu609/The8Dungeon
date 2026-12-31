package net.susu609.the8dungeon.gametest;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.network.ICustomPacket;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkHooks;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.character.CharacterCreation;
import net.susu609.the8dungeon.network.*;
import net.susu609.the8dungeon.rune.ClientRuneState;
import net.susu609.the8dungeon.world.level.block.entity.event.EventResolution;

import java.util.List;

/** A client must not be able to send packets meant for clients. */
@GameTestHolder(Susu609Mod.MODID)
@PrefixGameTestTemplate(false)
public class PacketDirectionGameTests {

    @GameTest(template = "empty")
    public static void clientPacketsRefusedByServer(GameTestHelper h) {
        List<String> before = ClientRuneState.runes;
        List<Object> packets = List.of(
                new ClientboundDungeonSeedPacket(true, 999L, 1),
                new ClientboundEffectStacksPacket(1, MobEffects.POISON, 5),
                new ClientboundEventResultPacket(1, EventResolution.SUCCESS),
                new ClientboundOpenEventPacket(1, "fake", List.of()),
                new ClientboundResourcesPacket(1F, 1F, 1F, 1F),
                new ClientboundRunOverPacket(Component.literal("fake"), 1, 0, 1),
                new ClientboundRuneListPacket(List.of("fake")),
                new ClientboundVisitedRoomsPacket(999L, 1, new int[]{1}));
        for (Object packet : packets)
            h.assertTrue(!serverAccepts(packet),
                    "Server accepted " + packet.getClass().getSimpleName());
        h.assertTrue(ClientRuneState.runes == before, "Fake Rune list was stored");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void serverPacketsStillArrive(GameTestHelper h) {
        List<Object> packets = List.of(
                new ServerboundCharacterPacket(new CharacterCreation()),
                new ServerboundEventChoicePacket(-1, "fake"));
        for (Object packet : packets)
            h.assertTrue(serverAccepts(packet),
                    "Server refused " + packet.getClass().getSimpleName());
        h.succeed();
    }

    /** Delivers the packet the way Forge does when a client sends it. */
    private static boolean serverAccepts(Object packet) {
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        ICustomPacket<?> payload = (ICustomPacket<?>)
                Susu609Mod.PACKET_HANDLER.toVanillaPacket(
                        packet, NetworkDirection.PLAY_TO_SERVER);
        try {
            return NetworkHooks.onCustomPayload(payload, connection);
        } catch (IllegalStateException refused) {
            return false;
        }
    }
}
