package com.standarts.stand;

import com.standarts.anim.AnimationLibrary;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.Rotations;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * PLACEHOLDER stand: a dyed-leather armor stand (orange + dark grey) so it renders with vanilla code.
 * Poses are driven by JSON clips from AnimationLibrary. Swap for a custom model/renderer when ready.
 */
public class StandEntity extends ArmorStand {
    private UUID ownerId;
    private AbilityRun run;

    public StandEntity(EntityType<StandEntity> type, Level level) {
        super(type, level);
        setShowArms(true);
        setCustomName(Component.literal("\u00a76\u300cDigital World\u300d"));
        setCustomNameVisible(true);
        setNoBasePlate(true);
        setNoGravity(true);
        setGlowingTag(true); // YBA-style aura outline
        setInvulnerable(true);
        setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.OBSERVER));          // robot-visor head
        setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.BLAZE_ROD)); // tactical antenna (orange to match the palette)
        setItemSlot(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, 0xFF8C1A));
        setItemSlot(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS, 0xFF8C1A));
        setItemSlot(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS, 0x3A3A3A));
    }

    private static ItemStack dyed(Item item, int rgb) {
        ItemStack s = new ItemStack(item);
        s.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
        return s;
    }

    public void setOwner(UUID id) { this.ownerId = id; }
    public boolean busy() { return run != null; }
    public void start(AbilityRun r) { this.run = r; }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;
        if (tickCount % 4 == 0) com.standarts.fx.Fx.aura((ServerLevel) level(), position()); // YBA-style idle aura
        com.standarts.fx.Fx.standAura((ServerLevel) level(), position(), tickCount);     // orbiting pixel cubes + scan ring
        int gp = tickCount % 90;
        if (gp == 0) glitch(1); else if (gp == 2) glitch(2); else if (gp == 4) glitch(0);
        ServerPlayer owner = ((ServerLevel) level()).getServer().getPlayerList().getPlayer(ownerId);
        if (owner == null || !owner.isAlive() || owner.level() != level()) { discard(); return; }
        if (run != null) {
            run.tick(this, owner);
            if (run.done()) run = null;
        } else {
            float yaw = owner.getYRot() * Mth.DEG_TO_RAD;
            Vec3 fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
            Vec3 pos = owner.position().add(fwd.scale(-1.0)).add(right.scale(0.9)).add(0, 0.15 + 0.1 * Mth.sin(tickCount * 0.1f), 0);
            place(pos, owner.getYRot());
            play("stand_idle", tickCount);
        }
    }

    /** Glitch flicker: swaps the armor colors for a few ticks (0 = normal). */
    private void glitch(int phase) {
        int a, b, c;
        if (phase == 1) { a = 0x00FFFF; b = 0xFF00FF; c = 0x39FF14; }
        else if (phase == 2) { a = 0x39FF14; b = 0x111111; c = 0xFF00FF; }
        else { a = 0xFF8C1A; b = 0xFF8C1A; c = 0x3A3A3A; }
        setItemSlot(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, a));
        setItemSlot(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS, b));
        setItemSlot(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS, c));
        if (phase != 0 && level() instanceof ServerLevel sl) com.standarts.fx.Fx.glitch(sl, position().add(0, 1, 0));
    }

    public void place(Vec3 p, float yaw) {
        setPos(p.x, p.y, p.z);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** Apply a placeholder animation clip to the stand's pose at the given tick. */
    public void play(String clip, float tick) {
        Map<String, float[]> b = AnimationLibrary.get(clip).sample(tick);
        pose(b, "head", this::setHeadPose);
        pose(b, "body", this::setBodyPose);
        pose(b, "right_arm", this::setRightArmPose);
        pose(b, "left_arm", this::setLeftArmPose);
        pose(b, "right_leg", this::setRightLegPose);
        pose(b, "left_leg", this::setLeftLegPose);
    }

    private static void pose(Map<String, float[]> b, String bone, Consumer<Rotations> setter) {
        float[] r = b.get(bone);
        if (r != null) setter.accept(new Rotations(r[0], r[1], r[2]));
    }
}
