package net.susu609.the8dungeon.world.level.block.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class PropEntity extends Entity {
    // Client cần biết vẽ block nào -> dữ liệu đồng bộ
    private static final EntityDataAccessor<BlockState> DATA_STATE = SynchedEntityData.defineId(PropEntity.class, EntityDataSerializers.BLOCK_STATE);

    public PropEntity(EntityType<? extends PropEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_STATE, Blocks.STONE_BRICKS.defaultBlockState());
    }

    public BlockState getBlockState() {
        return this.entityData.get(DATA_STATE);
    }

    public void setBlockState(BlockState state) {
        this.entityData.set(DATA_STATE, state);
    }

    // Lưu / đọc khi chunk được ghi xuống đĩa
    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("BlockState", NbtUtils.writeBlockState(getBlockState()));

    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("BlockState")) {
            //noinspection resource
            this.setBlockState(NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), tag.getCompound("BlockState")));
        }
    }

    /** Kích thước (rộng X, cao Y, sâu Z) tính bằng block, khi entity nhìn về nam (yaw = 0). */
    protected Vec3 size() {
        // mặc định: lấy từ sized(...) của EntityType -> bệ đỡ không phải sửa gì
        return new Vec3(this.getBbWidth(), this.getBbHeight(), this.getBbWidth());
    }

    @Override
    protected @NotNull AABB makeBoundingBox() {
        Vec3 s = size();
        // yaw làm tròn về 0/90/180/270 -> "phần tư" 0..3 (floorMod để yaw âm vẫn đúng)
        int quarter = Math.floorMod(Math.round(this.getYRot() / 90F), 4);
        // quay 90 hoặc 270 độ: chiều rộng chuyển sang trục Z
        double w = quarter % 2 == 0 ? s.x : s.z;
        double d = quarter % 2 == 0 ? s.z : s.x;
        Vec3 p = this.position();   // tâm đáy entity
        return new AABB(p.x - w / 2, p.y, p.z - d / 2, p.x + w / 2, p.y + s.y, p.z + d / 2);
    }

    /**
     * The visible shape in world space, for
     * shadows. Collision still uses the one
     * bounding box.
     */
    public List<AABB> shapeBoxes() {
        return List.of(getBoundingBox());
    }

    @Override
    public void setYRot(float yRot) {
        super.setYRot(yRot);
        this.setBoundingBox(this.makeBoundingBox());   // đổi hướng thì tính lại hộp
    }

    // Cư xử như khối
    @Override
    public boolean canBeCollidedWith() {   // không đi xuyên, đứng lên được
        return true;
    }

    @Override
    public boolean isPickable() {   // nhắm chuột trúng, tương tác được
        return true;
    }

    // Solid box: walking entities stop at
    // the edge and never overlap,
    // so vanilla LivingEntity.pushEntities
    // never fires.
    // Look slightly outside the box for
    // living entities pressing against it.
    private static final double TOUCH = 0.05;
    private static final double PUSH = 0.05;
            // speed added per touching
            // entity per tick
    private static final double FRICTION = 0.6;

    /**
     * Pushable by default. Subclasses that
     * must stay fixed
     * (Gate, Pedestal) override this and
     * return false.
     * Independent of collision
     * (canBeCollidedWith),
     * interaction (isPickable/interact) and
     * damage (hurt).
     */
    @Override
    public boolean isPushable() {
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide ||
                !isPushable()) return;
        Vec3 v = getDeltaMovement();
        for (Entity e : level().getEntities(
                this,
                getBoundingBox().inflate(TOUCH,
                        -0.01, TOUCH),
                e -> e instanceof LivingEntity &&
                        e.isAlive()
                        && !e.isSpectator() &&
                        !e.noPhysics)) {
            double dx = getX() - e.getX();
            double dz = getZ() - e.getZ();
            double len = Math.sqrt(
                    dx * dx + dz * dz);
            if (len < 1.0E-4) continue;
            v = v.add(dx / len * PUSH, 0,
                    dz / len * PUSH);
        }
        if (v.lengthSqr() < 1.0E-6) {
            if (!v.equals(Vec3.ZERO))
                setDeltaMovement(Vec3.ZERO);
            return;
        }
        move(MoverType.SELF,
                v);   // collides with
        // blocks; gravity unchanged (noGravity)
        setDeltaMovement(v.multiply(FRICTION, 0,
                FRICTION));
    }
}