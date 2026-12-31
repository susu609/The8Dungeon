package net.susu609.the8dungeon.autoplay;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerGamePacketListener;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.susu609.the8dungeon.world.combat.CombatDamage;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;

/**
 * The body of the bot: a real ServerPlayer, so damage, stamina, Runes and room rules all treat it
 * like a person. BotBrain decides, this class only moves and clicks. Clicks are sent as packets;
 * walking is simulated on the server, since there is no client to send positions.
 */
public final class BotPlayer extends ServerPlayer {
    private static final String NAME = "AutoPlayBot";
    private static final int CHUNK_UPDATE_TICKS = 10;
    /** Same length as client AttackSlow, which never runs for a bot. */
    private static final int SWING_SLOW_TICKS = 10;

    private final BotBrain brain;
    private final PacketLog packets = new PacketLog(this);
    private final @Nullable BotRecorder recorder;
    private int slowTicks;
    private float slowFactor = 1F;

    private BotPlayer(MinecraftServer server, BotProfile profile, @Nullable Path replay) {
        super(server, server.overworld(), new GameProfile(UUIDUtil.createOfflinePlayerUUID(NAME), NAME));
        this.brain = new BotBrain(this, profile);
        this.recorder = replay == null ? null : new BotRecorder(this, replay);
    }

    /** @param replay file to record the run to, or null */
    static BotPlayer join(MinecraftServer server, BotProfile profile, Vec3 pos, @Nullable Path replay) {
        BotPlayer bot = new BotPlayer(server, profile, replay);
        server.getPlayerList().placeNewPlayer(new BotConnection(bot.packets), bot);
        bot.setGameMode(GameType.SURVIVAL);
        bot.teleportTo(pos.x, pos.y, pos.z);
        profile.applyTo(bot);
        if (bot.recorder != null) bot.recorder.showBot();
        return bot;
    }

    void leave() {
        server.getPlayerList().remove(this);
    }

    /** Every run starts clean: whatever an earlier bot left on disk is ignored. */
    @Override
    public void load(CompoundTag tag) {
    }

    @Override
    public void tick() {
        if (tickCount % CHUNK_UPDATE_TICKS == 0) {
            connection.resetPosition();
            serverLevel().getChunkSource().move(this);
        }
        stopWalking();
        if (isAlive()) brain.tick();
        super.tick();
        doTick();   // normally called by the connection when a client is there
        if (slowTicks > 0) slowTicks--;
        if (recorder != null) recorder.tick();
    }

    void stopWalking() {
        xxa = 0F;
        zza = 0F;
    }

    void lookAt(Vec3 point) {
        Vec3 d = point.subtract(getEyePosition());
        setYRot((float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F);
        setXRot((float) -(Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG));
        setYHeadRot(getYRot());
    }

    /** Walks towards a point without turning, like holding the matching movement keys. */
    void walkTowards(Vec3 point) {
        Vec3 d = new Vec3(point.x - getX(), 0, point.z - getZ());
        if (d.lengthSqr() < 1.0E-4) return;
        d = d.normalize();
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        float speed = slowTicks > 0 ? slowFactor : 1F;
        zza = (float) (-d.x * Mth.sin(yaw) + d.z * Mth.cos(yaw)) * speed;
        xxa = (float) (d.x * Mth.cos(yaw) + d.z * Mth.sin(yaw)) * speed;
    }

    void use(Entity target) {
        send(ServerboundInteractPacket.createInteractionPacket(target, false, InteractionHand.MAIN_HAND),
                "use " + AutoPlay.nameOf(target));
    }

    @Nullable BotRecorder recorder() {
        return recorder;
    }

    PacketLog packets() {
        return packets;
    }

    /** Clicks go through the real packet handler, so the server checks them like those of a person. */
    private void send(Packet<ServerGamePacketListener> packet, String meaning) {
        packets.toServer(packet, meaning);
        packet.handle(connection);
    }

    /** False when the swing did not happen, for example without enough stamina. */
    boolean strike(LivingEntity target) {
        send(ServerboundInteractPacket.createAttackPacket(target, false), "attack " + AutoPlay.nameOf(target));
        if (getAttackStrengthScale(0.5F) >= 1F) return false;
        send(new ServerboundSwingPacket(InteractionHand.MAIN_HAND), "swing");
        if (recorder != null) recorder.showSwing();
        slowTicks = SWING_SLOW_TICKS;
        slowFactor = CombatDamage.attackMoveFactor(this);
        return true;
    }
}
