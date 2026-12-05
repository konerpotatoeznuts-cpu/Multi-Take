# Stand Arts (Fabric, Minecraft 26.2)

## Controls (all rebindable: press K, or Controls > Stand Arts Controls)
| Action | Default | Geyser / Bedrock gesture |
|---|---|---|
| Summon / dismiss Digital World | **G** | summon: double Shift, Jump, Right-click; dismiss: double Shift + Right-click |
| Indiv Barrage | **E** | Shift + Right-click |
| Nice Guts... | **T** | double Shift + Left-click |
| Game menu | **B** | double Shift + Jump |
| Stand M1 (4-hit chain) | **Left-click** while the stand is out | |

While the stand is out you can't open your inventory, your own hits are off (the stand punches), and keys that clash with a stand key
(E inventory, T chat) are freed temporarily; open chat with the command key `/` meanwhile. They come back when the stand is dismissed
or any menu opens. Turn gestures off in the controls screen if Shift+Right-click gets in the way.

Held combos: in the controls screen click an action, hold Shift/Ctrl/Alt, press a key (e.g. Shift + 2). Backspace unbinds. Saved in `config/standarts-controls.json`.
Other defaults: **Q** dash / quick step, **R** ultimate (Saitama awaken, Sonic Light Speed Dash), **Z X C V** Sonic/Mario skills, **1 2 3 4** Saitama moves.
(The old L-L-L / L-R-L / R-R-R click combos are gone.)

Game modes (pick in the menu):

| Mode | Matches | Moves |
|---|---|---|
| Sonic | Sonic Generations (modern Sonic) | passive speed/jump boost, no fall damage; Z = boost (gauge shown on action bar); jump again in air = homing attack; Shift in air = stomp; Shift while running = slide; Q + A/D = quick step |
| Mario | Super Mario 64 | single/double/triple jump chain, Shift+jump = long jump (moving) or backflip (standing), jump at a wall = wall kick, Shift in air = ground pound, click in air = dive, click running = slide kick, click on ground = punch-punch-kick, stomp on enemies; Z/X/C = Wing / Metal / Vanish Cap |
| Saitama | The Strongest Battlegrounds - The Strongest Hero | M1 4-hit combo, Q dash, 1 Normal Punch (31%, 20s; Shock Wave at long range 10.5%), 2 Consecutive Punches (14.5%, 15s), 3 Shove (6.9%, 12.9% into a wall, 10s), 4 Uppercut (15%, 20s) |

Saitama damage is a percent of the target's max health, like the game. Tuning constants are at the top of `modes/ModeManager.java`.
Saitama ultimates: dealing/taking damage fills the bar; press **G** when full to awaken, then keys 1-4 become Death Counter (10s stance, kills the attacker), Table Flip, Serious Punch (70% close to 12% far), Omni-Directional Punch. Using one ends the awakening (ultimate numbers are rough).
Sonic extras: every hit on an enemy gives +1 ring and refills some boost; a hit with rings scatters them instead of hurting you (then 3s invulnerable); hold Shift while boosting to drift (wide arc); **G** = Light Speed Dash (10 rings).
Mario extras: SM64-style power meter (8 wedges on the action bar): hits cost 1-3 wedges, it slowly recovers, at 0 you die; Metal Cap makes you invulnerable.
Saitama M1 is now 3% / 3% / 4% / 5% of max health with the 4th hit launching.
Not done yet: ring pickups placed in the world, coins, Mario star/1-up systems, player/item animations, Blockbench (GeckoLib) stand model.

## Placeholders you replace
- `src/main/resources/data/standarts/animations/*.json` - keyframe clips (degrees). `stand_*` drive the stand's pose now.
  `player_*` and `item_*` clips are loaded by AnimationLibrary but NOT yet applied: hook them into player/item rendering
  (a PlayerModel mixin or a library like PlayerAnimator/GeckoLib) when you have your real animations.
- Stand model: currently a dyed-leather armor stand (orange + dark grey). Swap `StandEntity` + the renderer for your own model.
- Particles/sounds: orange + dark grey dust and vanilla sounds in `fx/Fx.java`.

## Build
Push to GitHub: the included Actions workflow builds the jar (Java 25). Or run `gradle build` locally.
Written without access to the 26.2 build tools, so expect to fix a few API-name compile errors on first build.

## Custom VFX
Custom particle types (`fx/ModParticles.java`, `client/FxParticle.java`): `hit` (impact star), `trail` (Sonic boost / light speed), `shockwave` (Saitama punches and ultimates),
`summon` (stand summon / dismiss). Sprites are `assets/standarts/textures/particle/*.png` (placeholders drawn from code) with definitions in `assets/standarts/particles/*.json`.
Replace the PNGs (same names) to restyle them; add more frames to a particle's JSON for animation. Sizes, lifetimes and fades are in `FxParticle.registerAll()`.

## Saitama VFX, finishers and cutscenes (from the showcase video)
- Normal Punch: launches the target with a smoke trail, debris and shockwave ring. Shove: ring + dust, wall impact debris. Uppercut: debris column + trail.
- Consecutive Punches: swarm of fists around the target with periodic rings. M1: debris on the 4th hit; **wall combo** (target pinned against a wall = bonus damage + stun).
- **Finishers:** if a base move kills the target you get a bigger flourish (Normal Punch / M1: double ring + debris ring, Consecutive: fists + light rays + flash,
  Shove: ring + smoke + debris, Uppercut: debris column + rays). All include screen shake.
- Serious Mode (awakened): **Death Counter** = purple flame stance, on trigger a cutscene (red brush kanji, then a fist with speed lines), 3 rings, debris, kill.
  **Table Flip** = ground erupts (double debris ring, rings, smoke). **Serious Punch** = 14-block wide line of debris and rings, 70% close to 12% far.
  **Omni-Directional Punch** = rays in every direction, fist swarm cutscene, huge debris and rings.
## Stand VFX (YBA-inspired, original art)
Summon: sparkles, orange flames, floating menacing marks, double ring, light rays, small shake. Idle: orange aura. Indiv Barrage: afterimage fists, "ORA!" text on every hit, flash on start.
Stand M1: "ORA!" text, 4th hit ring. Nice Guts...: debris ring + shockwave + shake on the smash.
Art: `assets/standarts/textures/particle/*.png` and `textures/gui/*.png` (death.png, cut_fist.png, speedlines.png) - replace with your own to restyle.

## Sound effects
45 original sounds (synthesized, no samples from any game or video) in `assets/standarts/sounds/*.ogg`, registered in `fx/ModSounds.java` and mapped in `sounds.json` (same names).
- **Indiv / Digital World:** retro 8-bit - `indiv_summon`, `indiv_dismiss`, `indiv_barrage`, `indiv_hit`, `indiv_m1`, `indiv_stab`, `indiv_smash`.
- **Sonic:** `sonic_ring`, `sonic_ring_loss`, `sonic_boost`, `sonic_homing`, `sonic_slide`, `sonic_stomp`, `sonic_quickstep`, `sonic_lsd`.
- **Mario:** `mario_jump` (pitched up for double/triple), `mario_longjump`, `mario_wallkick`, `mario_pound_spin`, `mario_pound_land`, `mario_dive`, `mario_punch`, `mario_kick`, `mario_stomp`, `mario_cap`.
- **Saitama:** `sai_m1`, `sai_dash`, `sai_np`, `big_impact`, `sai_cp`, `sai_shove`, `sai_upper`, `finisher`, `awaken`, `dc_stance`, `dc_hit`, `table_flip`, `serious_punch`, `omni`.
- **Shared:** `shockwave` (plays with every ring), `hit_confirm` (soft tick for the attacker on every hit).
- **Voice slots (silent placeholders - replace with your own files, same names, .ogg mono):** `voice_ora` (barrage start), `voice_summon`, `voice_dc` (Death Counter trigger), `voice_serious` (Serious Punch).
To swap any sound, overwrite its .ogg with yours (Ogg Vorbis, mono for positional audio) - no code change needed. To add a new one: add the file, a `sounds.json` entry, and a line in `ModSounds`.

## Game Items, Signal, Insert Coin, Digital World look
- **Y** = Game Items menu (Sonic: Ring Box, Speed Shoes, Invincibility, Chaos Emerald; Mario: Super Mushroom, Fire Flower, Super Star, 1-Up; Saitama: Training Weights, Energy Drink, Serious Orb).
  Items are temporary and vanish when the game is switched. Each costs food: low food = hungry, dizzy and slow, 0 = collapse.
- **I** = Insert Coin (stand must be out, 5 min cooldown): 10-block zone for 15 s with Sonic / Mario / Saitama / Tetris / RPG rules, neon arcade border, INSERT COIN / GAME START / GAME OVER banners.
- **Signal** (top-left bar while the stand is out): drops from damage, low health, low food, nausea/blindness. Low signal = LAG (inputs dropped) and corruption.
- Placeholder stand: robot-visor head, antenna, orbiting pixel cubes, scan ring, color glitch flicker, gold name tag, GAME START banner on summon.

## Characters (OC roster)
- **J** opens the character menu (pick one, read its details, select). Commands: `/character list`, `/character menu`, `/character select <id>`, `/character info <id>`, `/character clear`.
- You must pick **Digital World** before you can summon its stand (press G). Switching or clearing a character dismisses the stand and resets the game mode. The choice is saved per player in `config/standarts-characters.json`.
- **Adding an OC:** in `character/Characters.java` add a `CharacterDef` (id, display name, stand name, user, type, color, description, ability lines, `ready=true`, hooks for select/deselect).
  Then gate that character's abilities with `Characters.isSelected(player, "your_id")`, like `StandManager.toggle` does for Digital World. "OC Slot 2" is a greyed-out placeholder.

## Custom menus
All menus use a shared neon arcade look (`client/UiKit.java`): animated grid + scanlines backdrop, glass panels with corner brackets, hover glow/shimmer, icon cards, glitch title banners.
- **J / `/character menu`:** character select (cards + detail panel with portrait, stand, user, type, abilities, SELECT button).
- **B:** game select (Sonic / Mario / Saitama cards, NO GAME reset). **Y:** Game Items (rarity-colored cards). **I:** Insert Coin (game cards).
Art lives in `assets/standarts/textures/gui/` (`icon_*.png`, `portrait_<character id>.png`, `title_*.png`). To give a new OC a portrait, add `portrait_<id>.png` (64x64).

## Saitama accuracy pass (hit detection, dash, block, ragdoll)
- **Hitboxes hit everyone** in front (wide arc, bigger for big targets). Same for the stand's barrage and M1.
- **M1:** 3/3/4/4% (14%), ~0.35s between hits, 4th hit **ragdolls** (2s can't act, then 0.5s immunity). Can't block for 0.2s after a punch. Swing animation plays.
- **Dash (Q + direction):** forward/back = 5s cooldown, side = 2s (separate). Movement is applied on your client instantly (no lag). Side/back dash has i-frames; forward dash hits for 4%. Side/back dash while ragdolled = **ragdoll cancel**.
- **Block (hold F):** 180-degree front guard, slows you. Perfect block (press ~0.2s before the hit) negates it and staggers the attacker; two perfect blocks in a row = **Black Flash** (next M1 x6). Normal block takes 10%. Normal Punch (close), Shove, Uppercut **break guard**.
- **Wall combo:** 4th M1 or uppercut against a wall, then forward dash within ~0.2s = +12% (5s cooldown).
- **HUD:** cooldown seconds on each move + dash cooldowns, block hint.
- **Walking/camera:** body turning no longer jitters (the interpolation bug), turns faster.
- Cooldown/damage numbers come from several community wikis that disagree a little (for example Normal Punch 31%/20s vs 18.5%/13s). They are constants at the top of `modes/ModeManager.java`.
