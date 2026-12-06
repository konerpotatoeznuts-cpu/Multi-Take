package com.standarts;

import com.standarts.modes.ModeManager;
import com.standarts.net.ActionPayload;
import com.standarts.net.SyncPayload;
import com.standarts.stand.StandEntity;
import com.standarts.stand.StandManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import com.standarts.modes.GameMode;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

public class StandArtsMod implements ModInitializer {
    public static final String MOD_ID = "standarts";
    public static EntityType<StandEntity> STAND;

    private static boolean locked(Player p) {
        return p instanceof ServerPlayer sp && ModeManager.mode(sp) == GameMode.SAITAMA;
    }

    private static boolean standOut(Player p) {
        return p instanceof ServerPlayer sp && StandManager.get(sp) != null;
    }

    @Override
    public void onInitialize() {
        com.standarts.fx.ModParticles.register();
        com.standarts.fx.ModSounds.register();
        com.standarts.character.Characters.register();
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MOD_ID, "stand"));
        STAND = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.of(StandEntity::new, MobCategory.MISC).sized(0.6f, 1.9f).noSave().build(key));
        FabricDefaultAttributeRegistry.register(STAND, LivingEntity.createLivingAttributes());

        PayloadTypeRegistry.serverboundPlay().register(ActionPayload.TYPE, ActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SyncPayload.TYPE, SyncPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(com.standarts.net.FxPayload.TYPE, com.standarts.net.FxPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ActionPayload.TYPE, (payload, ctx) -> {
            ServerPlayer p = ctx.player();
            if (payload.action() != ActionPayload.SUMMON && payload.action() != ActionPayload.SELECT_GAME && payload.action() != ActionPayload.CHARACTER && payload.action() != ActionPayload.BLOCK_OFF && com.standarts.modes.Signal.blocks(p)) return; // lag / corruption
            switch (payload.action()) {
                case ActionPayload.ITEM_USE -> com.standarts.modes.GameItems.use(p, ModeManager.mode(p).ordinal(), payload.arg());
                case ActionPayload.COIN -> com.standarts.modes.InsertCoin.start(p, payload.arg());
                case ActionPayload.CHARACTER -> com.standarts.character.Characters.select(p, payload.arg());
                case ActionPayload.SUMMON -> StandManager.toggle(p);
                case ActionPayload.RUSH -> StandManager.ability(p, 0);
                case ActionPayload.LAUNCH -> StandManager.ability(p, 1);
                case ActionPayload.SELECT_GAME -> { if (StandManager.get(p) != null) ModeManager.select(p, payload.arg()); }
                case ActionPayload.STAND_M1 -> StandManager.m1(p);
                default -> ModeManager.onAction(p, payload.action(), payload.arg());
            }
        });

        // Saitama mode: the player cannot use items, break/place blocks, or hit with held items.
        UseItemCallback.EVENT.register((p, w, h) -> locked(p) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseBlockCallback.EVENT.register((p, w, h, hit) -> locked(p) ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackBlockCallback.EVENT.register((p, w, h, pos, dir) -> locked(p) ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackEntityCallback.EVENT.register((p, w, h, e, hit) -> (locked(p) || standOut(p)) ? InteractionResult.FAIL : InteractionResult.PASS);
        PlayerBlockBreakEvents.BEFORE.register((w, p, pos, state, be) -> !locked(p));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) { ModeManager.tick(p); com.standarts.modes.Signal.tick(p); }
            ModeManager.tickGlobal(server);
            com.standarts.modes.InsertCoin.tick(server);
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer p) {
                if (ModeManager.tryCounter(p, source) || ModeManager.cancelsFall(p, source) || ModeManager.absorbs(p, source, amount) || ModeManager.tryBlock(p, source, amount)) return false;
                ModeManager.onDamaged(p, amount);
                com.standarts.modes.Signal.hit(p, amount);
            }
            return true;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer p) ModeManager.onTaken(p, taken);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            StandManager.remove(handler.getPlayer());
            ModeManager.clear(handler.getPlayer());
        });
    }
}
