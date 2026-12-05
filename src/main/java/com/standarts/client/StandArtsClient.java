package com.standarts.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.standarts.StandArtsMod;
import com.standarts.net.ActionPayload;
import com.standarts.net.SyncPayload;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

/**
 * Client side: renderer, controls, gestures, Saitama-mode camera.
 *
 * Default controls (all rebindable with K -> Stand Arts Controls, held combos like Shift+2 supported):
 *   G summon/dismiss | E Indiv Barrage | T Nice Guts... | B game menu | left-click = stand M1 (stand out)
 * Geyser/Bedrock gestures (toggle in the controls screen):
 *   summon: double Shift, Jump, Right-click | dismiss: double Shift + Right-click (stand out)
 *   Indiv Barrage: Shift + Right-click | Nice Guts...: double Shift + Left-click | menu: double Shift + Jump
 */
public class StandArtsClient implements ClientModInitializer {
    static boolean summoned = false;
    static int mode = 0; // 0 none, 1 sonic, 2 mario, 3 saitama
    static boolean awakened = false;
    static int ult = 0;
    static int characterIdx = -1; // selected character (index into Characters.ALL), -1 = none

    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(StandArtsMod.MOD_ID, "main"));
    private static KeyMapping OPEN_CONTROLS;

    private static final Act[] SKILLS = {Act.SKILL1, Act.SKILL2, Act.SKILL3, Act.SKILL4};
    private static final Act[] MOVES = {Act.MOVE1, Act.MOVE2, Act.MOVE3, Act.MOVE4};

    private static boolean pAtk, pUse, pShift, pJump;
    private static long tick, lastShift = -99, shiftArmed = -99, jumpDone = -99;
    private static float facing, facingPrev;
    private static long dashFbReady, dashSideReady;
    private static boolean blockHeld;
    private static boolean facingInit;

    private static void send(int action) { send(action, 0); }
    private static void send(int action, int arg) { ClientPlayNetworking.send(new ActionPayload(action, arg)); }

    private static boolean shiftHeld() { return Minecraft.getInstance().options.keyShift.isDown(); }

    /** bit0 jump held, bit1 sneak held, bit2 moving, bit3 touching a wall. */
    private static int flags(Minecraft mc) {
        Options o = mc.options; int f = 0;
        if (o.keyJump.isDown()) f |= 1;
        if (o.keyShift.isDown()) f |= 2;
        if (o.keyUp.isDown() || o.keyDown.isDown() || o.keyLeft.isDown() || o.keyRight.isDown()) f |= 4;
        if (mc.player != null && mc.player.horizontalCollision) f |= 8;
        return f;
    }

    @Override
    public void onInitializeClient() {
        Binds.load();
        FxParticle.registerAll();
        Cutscene.register();
        ClientPlayNetworking.registerGlobalReceiver(com.standarts.net.FxPayload.TYPE, (payload, ctx) -> {
            if (payload.kind() == 7) ctx.client().gui.setScreen(new CharacterScreen(null));   // /character menu
            else if (payload.kind() == 8) characterIdx = payload.arg() - 1;                    // selected character (0 = none)
            else Cutscene.handle(payload.kind(), payload.arg());
        });
        EntityRendererRegistry.register(StandArtsMod.STAND, ctx -> new ArmorStandRenderer(ctx));
        SaitamaHud.register();
        OPEN_CONTROLS = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.standarts.controls", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY));

        // Saitama mode locks item use / block interaction; the stand does the hitting while it is out.
        UseItemCallback.EVENT.register((p, w, h) -> useLocked() ? InteractionResult.FAIL : InteractionResult.PASS);
        UseBlockCallback.EVENT.register((p, w, h, hit) -> useLocked() ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackBlockCallback.EVENT.register((p, w, h, pos, dir) -> mode == 3 ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackEntityCallback.EVENT.register((p, w, h, e, hit) -> (mode == 3 || summoned) ? InteractionResult.FAIL : InteractionResult.PASS);

        // Always give vanilla keys back before any screen (so Controls/pause never see them unbound), and on exit.
        ScreenEvents.BEFORE_INIT.register((client, screen, w, h) -> KeyGuard.restoreAll(client));
        ClientLifecycleEvents.CLIENT_STOPPING.register(KeyGuard::restoreAll);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> { mode = 0; summoned = false; facingInit = false; });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> KeyGuard.restoreAll(mc));

        ClientPlayNetworking.registerGlobalReceiver(SyncPayload.TYPE, (payload, ctx) -> {
            int prev = mode;
            summoned = payload.summoned();
            mode = payload.mode();
            awakened = payload.awakened();
            ult = payload.ult();
            Minecraft mc = ctx.client();
            if (mode == 3 && prev != 3) { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); facingInit = false; }
            if (mode != 3 && prev == 3) mc.options.setCameraType(CameraType.FIRST_PERSON);
        });
        ClientTickEvents.END_CLIENT_TICK.register(StandArtsClient::onTick);
    }

    private static int faceArg() { return (int) (Mth.wrapDegrees(facing) + 180) + 1; }

    /**
     * Saitama dash (Q + direction): the movement happens on the client instantly (no lag), the server handles
     * cooldowns (forward/back 5s, side 2s), i-frames, the dash hit and the wall combo.
     */
    private static void saitamaDash(Options o, Player pl) {
        boolean w = o.keyUp.isDown(), back = o.keyDown.isDown(), a = o.keyLeft.isDown(), d = o.keyRight.isDown();
        int type = (a != d) ? 1 : (back && !w ? 2 : 0); // 0 forward, 1 side, 2 back
        if (tick < (type == 1 ? dashSideReady : dashFbReady)) return;
        double yaw = Math.toRadians(pl.getYRot());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw), lx = Math.cos(yaw), lz = Math.sin(yaw);
        double dx, dz;
        if (type == 1) { double sg = a ? 1 : -1; dx = lx * sg; dz = lz * sg; }
        else if (type == 2) { dx = -fx; dz = -fz; }
        else { dx = fx; dz = fz; }
        if (type == 1) dashSideReady = tick + 40; else dashFbReady = tick + 100;
        double sp = type == 1 ? 1.4 : 2.0;
        pl.setDeltaMovement(dx * sp, Math.max(0.1, pl.getDeltaMovement().y), dz * sp);
        float yawDeg = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        if (type == 0) facing = yawDeg;
        send(ActionPayload.DASH, type * 1000 + (int) (Mth.wrapDegrees(yawDeg) + 180) + 1);
    }

    private static boolean useLocked() {
        return mode == 3 || (summoned && Binds.gestures && shiftHeld());
    }

    private static void onTick(Minecraft mc) {
        if (mc.player == null) return;
        Options o = mc.options;
        Player pl = mc.player;
        Cutscene.tick(mc);

        // --- Saitama mode: forced third person + Roblox-style body facing ---
        if (mode == 3) {
            if (o.getCameraType() == CameraType.FIRST_PERSON) o.setCameraType(CameraType.THIRD_PERSON_BACK);
            pl.getInventory().setSelectedSlot(0); // number keys / scroll never change the held slot
            float cam = pl.getYRot();
            if (!facingInit) { facing = cam; facingPrev = cam; facingInit = true; }
            int f = (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0);
            int s = (o.keyLeft.isDown() ? 1 : 0) - (o.keyRight.isDown() ? 1 : 0);
            if (f != 0 || s != 0) {
                double r = Math.toRadians(cam);
                double dx = -Math.sin(r) * f + Math.cos(r) * s, dz = Math.cos(r) * f + Math.sin(r) * s;
                facing = Mth.approachDegrees(facing, (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG), 60f);
            }
            pl.yBodyRotO = facingPrev; pl.yBodyRot = facing;   // body turns toward movement direction (smooth: uses OUR previous value),
            pl.yHeadRotO = facingPrev; pl.yHeadRot = facing;   // camera keeps free mouse-look
            facingPrev = facing;
        }

        // --- no inventory while the stand is out ---
        boolean screenOpen = mc.gui.screen() != null;
        if (summoned && (mc.gui.screen() instanceof InventoryScreen || mc.gui.screen() instanceof CreativeModeInventoryScreen)) {
            mc.gui.setScreen(null);
            screenOpen = false;
        }

        // --- free vanilla keys that clash with the bindings that matter right now ---
        KeyGuard.update(mc, screenOpen ? Set.of() : Binds.activeCodes(summoned, mode));
        Binds.poll(screenOpen);
        if (screenOpen) return;
        tick++;

        while (OPEN_CONTROLS.consumeClick()) mc.gui.setScreen(new ControlsScreen());

        boolean atk = o.keyAttack.isDown(), use = o.keyUse.isDown(), sh = o.keyShift.isDown(), jp = o.keyJump.isDown();
        boolean atkE = atk && !pAtk, useE = use && !pUse, shE = sh && !pShift, jpE = jp && !pJump;
        pAtk = atk; pUse = use; pShift = sh; pJump = jp;
        boolean air = !pl.onGround();

        if (shE) {
            if (tick - lastShift <= 8) shiftArmed = tick; // double-tap Shift
            lastShift = tick;
            send(ActionPayload.SNEAK_AIR, flags(mc));     // server decides air (stomp / ground pound) vs ground (slide)
        }
        if (jpE) send(air ? ActionPayload.JUMP_AIR : ActionPayload.JUMP_GROUND, flags(mc));

        // --- Geyser / Bedrock gestures ---
        if (Binds.gestures) {
            boolean armed = shiftArmed > 0 && tick - shiftArmed <= 30;
            if (summoned) {
                if (armed && jpE) { mc.gui.setScreen(new GameSelectScreen()); shiftArmed = -99; }          // double Shift + Jump = menu
                else if (armed && atkE) { send(ActionPayload.LAUNCH); shiftArmed = -99; atkE = false; } // double Shift + L-click = Nice Guts...
                else if (armed && useE) { send(ActionPayload.SUMMON); shiftArmed = -99; useE = false; } // double Shift + R-click = dismiss
                else if (sh && useE) { send(ActionPayload.RUSH); useE = false; }                        // Shift + R-click = Indiv Barrage
            } else {
                if (armed && jpE) jumpDone = tick;                                                      // double Shift, Jump, R-click = summon
                if (useE && jumpDone > 0 && tick - jumpDone <= 20) { send(ActionPayload.SUMMON); jumpDone = -99; shiftArmed = -99; useE = false; }
            }
        }

        // --- left-click: stand M1 while the stand is out, otherwise the mode's own M1/attack ---
        if (atkE) {
            if (summoned) send(ActionPayload.STAND_M1);
            else if (mode != 0) send(ActionPayload.ATTACK, mode == 3 ? faceArg() : flags(mc));
        }

        // --- rebindable bindings ---
        if (Binds.fired(Act.SUMMON)) send(ActionPayload.SUMMON);
        if (Binds.fired(Act.CHARACTERS)) mc.gui.setScreen(new CharacterScreen(null));
        if (mode != 0 && Binds.fired(Act.ITEMS)) { // Game Items menu (sub-ability)
            String[] lb = com.standarts.modes.GameItems.labels(mode);
            if (lb.length > 0) mc.gui.setScreen(ListScreen.items(mode, i -> send(ActionPayload.ITEM_USE, i)));
        }
        if (summoned && Binds.fired(Act.COIN)) // Insert Coin (signature technique)
            mc.gui.setScreen(ListScreen.coin(i -> send(ActionPayload.COIN, i)));
        if (summoned) {
            if (Binds.fired(Act.BARRAGE)) send(ActionPayload.RUSH);
            if (Binds.fired(Act.NICE_GUTS)) send(ActionPayload.LAUNCH);
            if (Binds.fired(Act.MENU)) mc.gui.setScreen(new GameSelectScreen());
        }
        if (mode != 0) {
            if (Binds.fired(Act.ULT)) send(ActionPayload.ULT);
            if (Binds.fired(Act.DASH)) {
                if (mode == 3) saitamaDash(o, pl);
                else send(ActionPayload.DASH, o.keyLeft.isDown() ? 1 : (o.keyRight.isDown() ? 2 : 0));
            }
            Act[] set = mode == 3 ? MOVES : SKILLS;
            for (int i = 0; i < 4; i++) if (Binds.fired(set[i])) send(ActionPayload.SKILL1 + i, mode == 3 ? faceArg() : 0);
            if (mode == 3) { // hold to block
                boolean h = Binds.held(Act.BLOCK);
                if (h != blockHeld) { blockHeld = h; send(h ? ActionPayload.BLOCK_ON : ActionPayload.BLOCK_OFF); }
            }
        }
    }
}
