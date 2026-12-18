package org.oxygen.module.modules.world;

import org.oxygen.utils.MinecraftWrapper;

import org.oxygen.annotations.EventTarget;
import org.oxygen.annotations.ModuleInfo;
import org.oxygen.event.events.MoveEvent;
import org.oxygen.event.events.Render3DEvent;
import org.oxygen.event.events.UpdateEvent;
import org.oxygen.injection.mixins.IPlayerControllerMP;
import org.oxygen.module.Category;
import org.oxygen.module.Module;
import org.oxygen.module.setting.BooleanValue;
import org.oxygen.module.setting.ItemSetting;
import org.oxygen.module.setting.ItemType;
import org.oxygen.module.setting.ModeValue;
import org.oxygen.module.setting.NumberValue;
import org.oxygen.utils.MoveUtils;
import org.oxygen.utils.ScaffoldUtils;
import org.oxygen.utils.block.BlockUtils;
import org.oxygen.utils.render.RenderUtil;
import org.oxygen.utils.rotation.Rotation;
import org.oxygen.utils.rotation.RotationManager;
import org.oxygen.utils.rotation.RotationPriority;
import org.oxygen.utils.rotation.RotationUtil;
import net.minecraft.block.Block;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@ModuleInfo(name = "Scaffold", category = Category.World)
public class Scaffold extends Module {

    private final ModeValue rotationSetting = setting(new ModeValue("Rotation", "Strict",
            new String[]{"None", "Strict", "Smooth", "Simple", "Lazy", "Offset"}));
    private final ModeValue fastSetting = setting(new ModeValue("FastScaffold", "Disabled",
            new String[]{"Disabled", "Vanilla", "Constant_A", "Constant_B", "Keep_Y_A"}));
    private final ModeValue precisionSetting = setting(new ModeValue("Precision", "High",
            new String[]{"Low", "Medium", "High", "VeryHigh"}));

    private final NumberValue motion = setting(new NumberValue("Motion", 1.0, 0.6, 1.2, 0.1));
    private final NumberValue fastMotion = setting(new NumberValue("FastMotion", 1.0, 0.6, 1.2, 0.1));

    private final BooleanValue autoSwap = setting(new BooleanValue("AutoSwap", false));
    private final BooleanValue highlightBlocks = setting(new BooleanValue("HighlightBlocks", true));
    private final BooleanValue safeWalk = setting(new BooleanValue("SafeWalk", false));
    private final BooleanValue noSwing = setting(new BooleanValue("NoSwing", true));
    private final BooleanValue rayCast = setting(new BooleanValue("RayCast", true));

    private final ModeValue towerMode = setting(new ModeValue("Tower", "None",
            new String[]{"None", "Normal"}));

    private final BooleanValue sprint = setting(new BooleanValue("Sprint", true));
    private final BooleanValue sneak = setting(new BooleanValue("Sneak", false));
    private final NumberValue sneakAfter = setting(new NumberValue("SneakTick", 1d, 1d, 10d, 1d));

    private static final EnumFacing[] SIDES = {
            EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.NORTH, EnumFacing.WEST
    };

    private static final double ROTATION_SPEED = 720.0;

    private static final long HIGHLIGHT_MS = 500L;

    private static final int SNEAK_RELEASE_TICKS = 2;

    private final ItemSetting blackList = setting(new ItemSetting("BlockBlacklist", ItemType.BLOCK, blockStacks(
            Blocks.air, Blocks.water, Blocks.flowing_water, Blocks.lava, Blocks.flowing_lava,
            Blocks.enchanting_table, Blocks.carpet, Blocks.glass_pane, Blocks.stained_glass_pane,
            Blocks.iron_bars, Blocks.snow_layer, Blocks.ice, Blocks.packed_ice, Blocks.coal_ore,
            Blocks.diamond_ore, Blocks.emerald_ore, Blocks.chest, Blocks.trapped_chest, Blocks.torch,
            Blocks.anvil, Blocks.noteblock, Blocks.jukebox, Blocks.tnt, Blocks.gold_ore, Blocks.lapis_ore,
            Blocks.lit_redstone_ore, Blocks.quartz_ore, Blocks.redstone_ore,
            Blocks.wooden_pressure_plate, Blocks.stone_pressure_plate,
            Blocks.light_weighted_pressure_plate, Blocks.heavy_weighted_pressure_plate,
            Blocks.stone_button, Blocks.wooden_button, Blocks.lever, Blocks.tallgrass, Blocks.tripwire,
            Blocks.tripwire_hook, Blocks.rail, Blocks.waterlily, Blocks.red_flower, Blocks.red_mushroom,
            Blocks.brown_mushroom, Blocks.vine, Blocks.trapdoor, Blocks.yellow_flower, Blocks.ladder,
            Blocks.furnace, Blocks.sand, Blocks.gravel, Blocks.ender_chest, Blocks.cactus,
            Blocks.dispenser, Blocks.dropper, Blocks.crafting_table, Blocks.web, Blocks.pumpkin,
            Blocks.sapling, Blocks.cobblestone_wall, Blocks.oak_fence, Blocks.redstone_torch
    )));

    private static List<ItemStack> blockStacks(Block... blocks) {
        List<ItemStack> list = new ArrayList<>();
        for (Block block : blocks) {
            Item item = Item.getItemFromBlock(block);
            if (item != null) {
                list.add(new ItemStack(item));
            }
        }
        return list;
    }

    private final Map<BlockPos, Long> placed = new HashMap<>();
    private final BlockPos.MutableBlockPos scratch = new BlockPos.MutableBlockPos();
    private final ArrayList<Vec3> candidates = new ArrayList<>();

    private boolean active;
    private boolean placeThisTick;
    private int keptY = -1;
    private int searchMode;
    private int delayTicks;
    private int airBelowTicks;
    private boolean forcePlace;
    private boolean placedAhead;
    private int startTick;
    private int jumpTick;
    private int placedCount;
    private int sneakTicksLeft;
    private boolean smoothSnap;

    private int fastState;
    private int fastTicks;
    private boolean fastEnabled;
    private double fastStrafeSpeed;
    private double fastMotionMul = 1.0;

    private BlockPos lastPlaced;
    private float aimYaw;
    private float aimPitch = 100.0f;
    private int aimVersion;
    private boolean aimPending;
    private boolean rotationRequested;
    private float curYaw;
    private float curPitch;
    private float restPitch = 86.0f;
    private float smoothLimit = 35.0f;
    private double yawOffset;
    private long placedAt;
    private long groundTicks;

    private float side;
    private float sideJitter;
    private float groundSide;

    private int swapBackSlot = -1;
    private int swappedTo = -1;

    private boolean sneakForced;
    private int sneakReleaseTicks;

    private long towerDownTime;
    private boolean towerBelowOpen;

    @EventTarget
    public void onUpdate(UpdateEvent event) {
        if (!MinecraftWrapper.isInGame()) {
            return;
        }
        if (mc.thePlayer.onGround) {
            ++groundTicks;
        } else {
            groundTicks = 0;
        }
        placedAhead = false;
        update();

        boolean wantSneak = false;
        if (sneakTicksLeft > 0) {
            wantSneak = true;
            --sneakTicksLeft;
        }
        if (safeWalk.getValue()) {
            wantSneak |= safeWalkSneak();
        }
        applySneak(wantSneak);

        if (active && placeThisTick) {
            placeThisTick = false;
            placeNow();
        }

        if (towerActive()) {
            towerTick();
        } else {
            towerDownTime = System.currentTimeMillis();
        }
        if (!rotationRequested) {
            requestRotation();
        }
    }

    @EventTarget
    public void onRender3D(Render3DEvent event) {
        if (!MinecraftWrapper.isInGame() || placed.isEmpty()) {
            return;
        }
        if (!highlightBlocks.getValue()) {
            return;
        }
        long now = System.currentTimeMillis();

        boolean wasBlend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean wasDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean wasTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        boolean wasLineSmooth = GL11.glIsEnabled(GL11.GL_LINE_SMOOTH);
        boolean wasLighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean wasDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        float wasLineWidth = GL11.glGetFloat(GL11.GL_LINE_WIDTH);

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableLighting();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);
        GL11.glLineWidth(2.0f);

        double viewerX = mc.getRenderManager().viewerPosX;
        double viewerY = mc.getRenderManager().viewerPosY;
        double viewerZ = mc.getRenderManager().viewerPosZ;

        Iterator<Map.Entry<BlockPos, Long>> iterator = placed.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, Long> entry = iterator.next();
            long since = now - Math.abs(entry.getValue());
            if (since >= HIGHLIGHT_MS) {
                iterator.remove();
                continue;
            }
            BlockPos pos = entry.getKey();
            float alpha = 1.0f - (float) since / (float) HIGHLIGHT_MS;
            GlStateManager.color(1f, 1f, 1f, alpha);
            RenderUtil.drawOutlinedBoundingBox(new AxisAlignedBB(
                    (double) pos.getX() - viewerX,
                    (double) pos.getY() - viewerY,
                    (double) pos.getZ() - viewerZ,
                    (double) pos.getX() + 1.0 - viewerX,
                    (double) pos.getY() + 1.0 - viewerY,
                    (double) pos.getZ() + 1.0 - viewerZ));
        }

        GlStateManager.color(1f, 1f, 1f, 1f);
        GL11.glLineWidth(wasLineWidth);
        if (wasLighting) {
            GlStateManager.enableLighting();
        } else {
            GlStateManager.disableLighting();
        }
        if (wasLineSmooth) {
            GL11.glEnable(GL11.GL_LINE_SMOOTH);
        } else {
            GL11.glDisable(GL11.GL_LINE_SMOOTH);
        }
        GlStateManager.depthMask(wasDepthMask);
        if (wasDepth) {
            GlStateManager.enableDepth();
        } else {
            GlStateManager.disableDepth();
        }
        if (wasTexture) {
            GlStateManager.enableTexture2D();
        } else {
            GlStateManager.disableTexture2D();
        }
        if (wasBlend) {
            GlStateManager.enableBlend();
        } else {
            GlStateManager.disableBlend();
        }
    }

    @EventTarget
    public void onMove(MoveEvent event) {
        if (!active) {
            return;
        }
        boolean fastApplied = fastStrafeSpeed > 0.0 || fastMotionMul != 1.0;
        if (fastStrafeSpeed > 0.0) {
            double rad = Math.toRadians(ScaffoldUtils.movementAngle());
            event.setX(mc.thePlayer.motionX = -Math.sin(rad) * fastStrafeSpeed);
            event.setZ(mc.thePlayer.motionZ = Math.cos(rad) * fastStrafeSpeed);
        }
        if (fastMotionMul != 1.0) {
            event.setX(event.getX() * fastMotionMul);
            event.setZ(event.getZ() * fastMotionMul);
        }
        fastStrafeSpeed = 0.0;
        fastMotionMul = 1.0;

        if (fastApplied || !mc.thePlayer.onGround || !ScaffoldUtils.isMoving()) {
            return;
        }

        double d = motion.getValue();
        if (d == 1.0) {
            return;
        }
        if (ScaffoldUtils.isDiagonal()) {
            d -= 0.02;
        }
        if (mc.thePlayer.ticksExisted - startTick <= 2) {
            d -= 0.05;
        }
        event.setX(event.getX() * d);
        event.setZ(event.getZ() * d);
    }

    /** True while Scaffold is enabled and actively handling blocks in hand. */
    public boolean isBridging() {
        return getToggle() && active;
    }

    /** The block Scaffold would place right now: held block, or the auto-swap target. */
    public ItemStack getCurrentBlock() {
        if (mc.thePlayer == null) {
            return null;
        }
        ItemStack held = mc.thePlayer.getHeldItem();
        if (isScaffoldBlock(held)) {
            return held;
        }
        if (!autoSwap.getValue()) {
            return null;
        }
        int slot = findBlockSlot();
        return slot < 0 ? null : mc.thePlayer.inventory.mainInventory[slot];
    }

    @Override
    public void onEnable() {
        if (MinecraftWrapper.getPlayer() == null) {
            return;
        }
        curYaw = mc.thePlayer.rotationYaw;
        curPitch = mc.thePlayer.rotationPitch;
        swapBackSlot = -1;
        swappedTo = -1;
        placed.clear();
        keptY = -1;
        active = false;
        delayTicks = 0;
        airBelowTicks = 0;
        towerDownTime = System.currentTimeMillis();
    }

    @Override
    public void onDisable() {
        stop();
        if (mc.gameSettings != null) {
            applySneak(false);
        }
    }

    private boolean safeWalkSneak() {
        if (!active || !MinecraftWrapper.isInGame()) {
            return false;
        }
        if (towerActive()) {
            sneakReleaseTicks = SNEAK_RELEASE_TICKS;
            return false;
        }
        EntityPlayerSP player = mc.thePlayer;
        boolean canSneak = player.onGround
                && !player.capabilities.isFlying
                && !player.isInWater()
                && !player.isRiding()
                && ScaffoldUtils.isMoving();
        if (canSneak && willStepOff()) {
            if (placedAhead) {
                sneakReleaseTicks = 0;
                return false;
            }
            sneakReleaseTicks = 0;
            return true;
        }
        if (sneakForced && ++sneakReleaseTicks < SNEAK_RELEASE_TICKS) {
            return true;
        }
        return false;
    }

    private boolean willStepOff() {
        EntityPlayerSP player = mc.thePlayer;
        double dx = player.motionX * (sneakForced ? 1.0 / 0.3 : 1.0);
        double dz = player.motionZ * (sneakForced ? 1.0 / 0.3 : 1.0);
        double len = Math.sqrt(dx * dx + dz * dz);
        double step = Math.max(0.3, len);
        if (len > 1.0e-4) {
            dx = dx / len * step;
            dz = dz / len * step;
        } else {
            dx = 0.0;
            dz = 0.0;
        }
        double nextX = player.posX + dx;
        double nextZ = player.posZ + dz;
        int belowY = MathHelper.floor_double(player.getEntityBoundingBox().minY - 0.01);
        double half = (double) player.width / 2.0;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int x = MathHelper.floor_double(nextX + (double) sx * half);
                int z = MathHelper.floor_double(nextZ + (double) sz * half);
                if (mc.theWorld.getBlockState(scratch.set(x, belowY, z)).getBlock()
                        .getMaterial().isSolid()) {
                    return false;
                }
            }
        }
        return true;
    }

    private void applySneak(boolean sneak) {
        if (sneak == sneakForced) {
            return;
        }
        sneakForced = sneak;
        int keyCode = mc.gameSettings.keyBindSneak.getKeyCode();
        if (sneak) {
            mc.gameSettings.keyBindSneak.pressed = true;
            sneakReleaseTicks = 0;
        } else if (keyCode > 0) {
            mc.gameSettings.keyBindSneak.pressed = Keyboard.isKeyDown(keyCode);
        } else {
            mc.gameSettings.keyBindSneak.pressed = false;
        }
    }

    private void update() {
        placeThisTick = false;
        rotationRequested = false;
        towerBelowOpen = false;
        if (mc.currentScreen != null || !mc.thePlayer.capabilities.allowEdit) {
            stop();
            return;
        }

        if (autoSwap.getValue()) {
            doAutoSwap();
        }

        ItemStack stack = mc.thePlayer.getHeldItem();
        if (!isScaffoldBlock(stack)) {
            if (!autoSwap.getValue() || findBlockSlot() == -1) {
                stop();
            }
            return;
        }

        if (!active) {
            startTick = mc.thePlayer.ticksExisted;
            restPitch = randomFloat(84.5f, 87.5f);
            yawOffset = ScaffoldUtils.randomOffset();
            placedCount = 0;
            delayTicks = 0;
            active = true;
        }
        active = true;

        if (sprint.getValue() && ScaffoldUtils.forwardHeld() && !mc.thePlayer.isSneaking()) {
            mc.thePlayer.setSprinting(true);
        }

        fastScaffoldTick();

        if (delayTicks > 0) {
            --delayTicks;
            return;
        }
        placeThisTick = true;
    }

    private void placeNow() {
        ItemStack stack = mc.thePlayer.getHeldItem();
        if (!isScaffoldBlock(stack)) {
            return;
        }
        BlockPos below = ScaffoldUtils.below(1.0);
        airBelowTicks = BlockUtils.isReplaceable(below) ? ++airBelowTicks : 0;
        towerBelowOpen = airBelowTicks > 0;

        forcePlace = false;
        if (airBelowTicks <= 0
                && safeWalk.getValue()
                && !towerActive()
                && mc.thePlayer.onGround
                && ScaffoldUtils.isMoving()
                && willStepOff()) {
            forcePlace = true;
        }

        long now = System.currentTimeMillis();
        placed.values().removeIf(t -> now - Math.abs(t) > HIGHLIGHT_MS);

        BlockPos pos = place(null, stack);
        forcePlace = false;
        if (pos == null) {
            return;
        }
        ++placedCount;
        if (sneak.getValue() && !towerActive()) {
            sneakTicksLeft = (int) sneakAfter.getValue();
        }
    }

    private Rotation requestRotation() {
        rotationRequested = true;
        if (!active) {
            return null;
        }
        if (RotationManager.isActive()) {
            Rotation rotation = RotationManager.getRotation();
            curYaw = rotation.getYaw();
            curPitch = rotation.getPitch();
        }
        float[] r = rotations(curYaw, curPitch);
        if (r == null) {
            return null;
        }
        curYaw = r[0];
        curPitch = r[1];
        Rotation requested = new Rotation(curYaw, curPitch);
        RotationManager.setRotations(
                requested,
                ROTATION_SPEED,
                null,
                RotationPriority.Highest,
                2
        );
        return requested;
    }

    private BlockPos place(BlockPos last, ItemStack stack) {
        BlockPos target = search(last);
        if (target == null) {
            return null;
        }
        EnumFacing facing = faceFor(target, null);
        if (facing == null) {
            return null;
        }
        BlockPos against = target.offset(facing.getOpposite());

        if (airBelowTicks <= 0 && !forcePlace) {
            aimPending = false;
            return null;
        }

        float prevYaw = aimYaw;
        float prevPitch = aimPitch;

        int version = aimVersion;
        MovingObjectPosition aimHit = aim(against, facing, -170.0f, curYaw);
        aimPending = aimVersion != version;
        if (aimHit == null) {
            return null;
        }

        switch (rotationSetting.getValue()) {
            case "Simple": {
                float moveAngle = ScaffoldUtils.movementAngle();
                if (Math.abs(moveAngle - aimYaw) < 100.0f) {
                    float diff = aimYaw - moveAngle;
                    diff = (diff + 540.0f) % 360.0f - 180.0f;
                    float step = 0.0f;
                    if (Math.abs(diff) >= 10.0f) {
                        step = Math.max(-10.0f, Math.min(diff, 10.0f));
                    }
                    aimYaw = moveAngle + step;
                    if (mc.thePlayer.onGround) {
                        aimPitch = 82.5f;
                    }
                }
                break;
            }
            case "Lazy": {
                if (prevPitch != 100.0f && ScaffoldUtils.rayTraceBlock(against, null,
                        mc.playerController.getBlockReachDistance(), prevYaw, prevPitch) != null) {
                    aimYaw = prevYaw;
                    aimPitch = prevPitch;
                }
                break;
            }
            default:
                break;
        }

        Rotation requested = requestRotation();
        if (requested == null) {
            return null;
        }
        MovingObjectPosition hit = ScaffoldUtils.rayTraceBlock(against, facing,
                mc.playerController.getBlockReachDistance(), requested.getYaw(), requested.getPitch());
        if (hit == null) {
            float dyaw = Math.abs(MathHelper.wrapAngleTo180_float(requested.getYaw() - aimYaw));
            float dpitch = Math.abs(requested.getPitch() - aimPitch);
            if (dyaw > 2.0f || dpitch > 2.0f) {
                return null;
            }
            hit = aimHit;
        }

        if (mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, stack, against, facing,
                clampCursor(hit.hitVec, against))) {
            ScaffoldUtils.swing(noSwing.getValue());
            lastPlaced = target;
            placedAt = System.currentTimeMillis();
            placed.put(target, placedAt);
            airBelowTicks = 0;
            if (forcePlace) {
                placedAhead = true;
            }
            return target;
        }
        return null;
    }

    private static Vec3 clampCursor(Vec3 hitVec, BlockPos against) {
        return new Vec3(
                clampCursorAxis(hitVec.xCoord - (double) against.getX()) + (double) against.getX(),
                clampCursorAxis(hitVec.yCoord - (double) against.getY()) + (double) against.getY(),
                clampCursorAxis(hitVec.zCoord - (double) against.getZ()) + (double) against.getZ());
    }

    private static double clampCursorAxis(double d) {
        return d < 0.001 ? 0.001 : (Math.min(d, 0.999));
    }

    private MovingObjectPosition aim(BlockPos pos, EnumFacing facing, float offset, float lastYaw) {
        if (!rayCast.getValue()) {
            float[] center = RotationUtil.getRotations(pos, facing);
            if (center == null) {
                return null;
            }
            aimYaw = center[0];
            aimPitch = center[1];
            ++aimVersion;
            Vec3 point = new Vec3(pos.getX() + 0.5 + facing.getFrontOffsetX() * 0.5,
                    pos.getY() + 0.5 + facing.getFrontOffsetY() * 0.5,
                    pos.getZ() + 0.5 + facing.getFrontOffsetZ() * 0.5);
            return new MovingObjectPosition(MovingObjectPosition.MovingObjectType.BLOCK, point, facing, pos);
        }

        float[] r = ScaffoldUtils.searchBlockRotation(pos, facing, offset, precision(), lastYaw, false);
        if (r == null) {
            return null;
        }
        aimYaw = r[0];
        aimPitch = r[1];
        ++aimVersion;

        if ("Smooth".equals(rotationSetting.getValue()) && lastPlaced != null && groundTicks <= 3) {
            smoothLimit = 35.0f + (float) Math.random();
            float diff = MathHelper.wrapAngleTo180_float(aimYaw - lastYaw);
            if (Math.abs(diff) > smoothLimit) {
                return null;
            }
        }

        return ScaffoldUtils.rayTraceBlock(pos, facing,
                mc.playerController.getBlockReachDistance(), aimYaw, aimPitch);
    }

    private BlockPos search(BlockPos last) {
        searchMode = 0;
        String fast = fastSetting.getValue();
        if (keptY != -1 && canFastScaffold(fast)) {
            if ("Keep_Y_A".equals(fast)) {
                searchMode = 2;
            }
        }
        return candidates(searchMode, keptY) ? firstPlaceable(last) : null;
    }

    private boolean candidates(int mode, int y) {
        candidates.clear();

        for (int i = -5; i <= 5; ++i) {
            for (int j = -5; j <= 5; ++j) {
                for (int k = -3; k <= -1; ++k) {
                    int by = MathHelper.floor_double(mc.thePlayer.posY) + k;
                    if (mode > 0 && by != y) {
                        continue;
                    }
                    double px = mc.thePlayer.posX + (double) i;
                    double pz = mc.thePlayer.posZ + (double) j;
                    scratch.set(MathHelper.floor_double(px), by, MathHelper.floor_double(pz));
                    if (BlockUtils.isReplaceable(scratch)) {
                        continue;
                    }
                    for (int n = -1; n <= 1; n += 2) {
                        switch (mode) {
                            case 0:
                                candidates.add(new Vec3(px + (double) n, (double) by, pz));
                                candidates.add(new Vec3(px, (double) by, pz + (double) n));
                            case 1:
                                candidates.add(new Vec3(px, (double) (by + n), pz));
                                break;
                            case 2:
                                candidates.add(new Vec3(px + (double) n, (double) by, pz));
                                candidates.add(new Vec3(px, (double) by, pz + (double) n));
                                break;
                            default:
                                break;
                        }
                    }
                }
            }
        }

        if (candidates.isEmpty()) {
            return false;
        }

        HashSet<Long> seen = new HashSet<>(candidates.size() * 2);
        ArrayList<Vec3> unique = new ArrayList<>(candidates.size());
        for (Vec3 vec : candidates) {
            long key = Double.doubleToLongBits(vec.xCoord)
                    ^ Double.doubleToLongBits(vec.yCoord) * 31L
                    ^ Double.doubleToLongBits(vec.zCoord) * 31L * 31L;
            if (seen.add(key)) {
                unique.add(vec);
            }
        }
        candidates.clear();
        candidates.addAll(unique);

        final double x = mc.thePlayer.posX;
        final double z = mc.thePlayer.posZ;
        double fy = mc.thePlayer.posY - 1.0;
        if (!mc.thePlayer.onGround && !ScaffoldUtils.jumpKeyDown() && !canFastScaffold(fastSetting.getValue())) {
            fy -= 1.0;
        }
        final double feetY = fy;

        Comparator<Vec3> comparator = Comparator.comparingDouble(
                p -> (p.xCoord - x) * (p.xCoord - x) + (p.yCoord - feetY) * (p.yCoord - feetY) + (p.zCoord - z) * (p.zCoord - z));

        if (forcePlace) {
            final int footY = MathHelper.floor_double(mc.thePlayer.posY) - 1;
            candidates.removeIf(p -> Math.abs(p.yCoord - footY) > 0.01
                    || Math.abs(p.xCoord - x) > 2.05
                    || Math.abs(p.zCoord - z) > 2.05);
            double rad = Math.toRadians(ScaffoldUtils.movementAngle());
            final double dirX = -Math.sin(rad);
            final double dirZ = Math.cos(rad);
            comparator = Comparator.<Vec3>comparingDouble(
                            p -> -((p.xCoord - x) * dirX + (p.zCoord - z) * dirZ))
                    .thenComparingDouble(p -> (p.xCoord - x) * (p.xCoord - x)
                            + (p.yCoord - feetY) * (p.yCoord - feetY)
                            + (p.zCoord - z) * (p.zCoord - z));
        } else if (mc.thePlayer.ticksExisted - startTick <= 3) {
            double yaw = mc.thePlayer.rotationYaw * ((float) Math.PI / 180);
            final double dirX = -Math.sin(yaw);
            final double dirZ = Math.cos(yaw);
            comparator = comparator.thenComparingDouble(p -> -((p.xCoord - x) * dirX + (p.zCoord - z) * dirZ));
        }
        candidates.sort(comparator);
        return true;
    }

    private BlockPos firstPlaceable(BlockPos last) {
        for (Vec3 vec : candidates) {
            scratch.set(MathHelper.floor_double(vec.xCoord), MathHelper.floor_double(vec.yCoord), MathHelper.floor_double(vec.zCoord));
            if (!BlockUtils.isReplaceable(scratch) || faceFor(scratch, last) == null) {
                continue;
            }
            return new BlockPos(scratch);
        }
        return null;
    }

    public EnumFacing faceFor(BlockPos pos, BlockPos only) {
        BlockPos down = pos.down();
        if (canPlaceAgainst(down) && (only == null || down.equals(only))) {
            return EnumFacing.UP;
        }
        double dx = mc.thePlayer.posX - ((double) pos.getX() + 0.5);
        double dz = mc.thePlayer.posZ - ((double) pos.getZ() + 0.5);
        EnumFacing facing = Math.abs(dx) > Math.abs(dz)
                ? (dx > 0.0 ? EnumFacing.EAST : EnumFacing.WEST)
                : (dz > 0.0 ? EnumFacing.SOUTH : EnumFacing.NORTH);
        BlockPos toward = pos.offset(facing);
        if (canPlaceAgainst(toward) && (only == null || toward.equals(only))) {
            return facing.getOpposite();
        }
        for (EnumFacing side : SIDES) {
            if (side == facing) {
                continue;
            }
            BlockPos other = pos.offset(side);
            if (!canPlaceAgainst(other)) {
                continue;
            }
            if (only != null && !other.equals(only)) {
                continue;
            }
            return side.getOpposite();
        }
        return null;
    }

    private boolean canPlaceAgainst(BlockPos pos) {
        return ScaffoldUtils.canPlaceAgainst(pos, placed, sincePlace());
    }

    private float[] rotations(float f, float f2) {
        String mode = rotationSetting.getValue();
        if (!active || "None".equals(mode)) {
            return null;
        }

        if ("Offset".equals(mode)) {
            float signed = (float) Math.toDegrees(Math.atan2(-ScaffoldUtils.strafeInput(), ScaffoldUtils.forwardInput()));
            float raw = mc.thePlayer.rotationYaw + signed;
            float wrapped = (raw % 360.0f + 360.0f) % 360.0f;
            float within = wrapped % 90.0f;
            float target;
            if (!(within >= 80.0f) && !(within < 10.0f)) {
                target = within >= 10.0f && within < 45.0f ? 45.0f : -45.0f;
            } else {
                target = -45.0f;
            }
            if (!mc.thePlayer.onGround && groundSide != 0.0f) {
                target = groundSide;
            } else {
                groundSide = target;
            }
            if (target != side) {
                side = target;
                sideJitter = (float) (Math.signum(target) * randomBetween(0.02, 0.08));
            }
            aimYaw = ScaffoldUtils.movementAngle() + (target + sideJitter);
        }

        long since = sincePlace();

        if ("Smooth".equals(mode) && lastPlaced != null && groundTicks <= 3) {
            float yaw = aimYaw;
            float pitch = aimPitch;
            float limit = smoothLimit;
            if (smoothSnap) {
                smoothSnap = false;
                limit = 81.0f + randomFloat(-2.0f, 2.0f);
            }
            float diff = MathHelper.wrapAngleTo180_float(yaw - f);
            if (Math.abs(diff) > limit) {
                yaw = f + (diff > 0.0f ? limit : -limit);
            }
            return ScaffoldUtils.fixSensitivity(yaw, pitch, f, f2);
        }

        if (aimPitch != 100.0f && (aimPending || since < holdTime())) {
            float yaw = aimYaw;
            float pitch = aimPitch;
            if (since > 5L && ScaffoldUtils.isMoving() && Math.random() > 0.3) {
                yaw = (float) ((double) yaw + randomBetween(0.05, 0.5) * (Math.random() < 0.5 ? 1 : -1));
                pitch += ScaffoldUtils.randomOffset();
            }
            return ScaffoldUtils.fixSensitivity(yaw, pitch, f, f2);
        }

        if (aimPitch != 100.0f) {
            aimPitch = 100.0f;
        }

        int n = mc.thePlayer.ticksExisted - startTick;
        float targetYaw = ScaffoldUtils.movementAngle();
        float targetPitch = "Simple".equals(mode) ? 82.5f : restPitch;
        targetYaw += (float) yawOffset;
        targetPitch += ScaffoldUtils.randomOffset();

        if (n <= 2 && !mc.thePlayer.onGround && mc.thePlayer.ticksExisted - jumpTick > 3) {
            BlockPos target = search(null);
            if (target != null) {
                EnumFacing facing = faceFor(target, null);
                if (facing != null && facing != EnumFacing.UP) {
                    BlockPos against = target.offset(facing.getOpposite());
                    float[] r = ScaffoldUtils.searchBlockRotation(against, facing, -170.0f, precision(), f, false);
                    if (r != null) {
                        targetYaw = r[0];
                        targetPitch = r[1];
                    }
                }
            }
        } else if ("Offset".equals(mode)) {
            targetYaw = aimYaw;
        }

        float yaw = targetYaw;
        float pitch = targetPitch;
        if (n <= 2) {
            float t = n != 0 ? (n != 2 ? 0.8f : 0.55f) : 0.3f;
            t = (float) ((double) t + randomBetween(-0.02, 0.02));
            yaw = f + t * (targetYaw - f);
            pitch = f2 + t * (targetPitch - f2);
            if (Math.abs(yaw - targetYaw) < 5.0f) {
                delayTicks = 0;
            }
        }

        float[] r = ScaffoldUtils.fixSensitivity(yaw, pitch, f, f2);
        yaw = r[0];
        if (yaw != f) {
            pitch = r[1];
            yawOffset = ScaffoldUtils.randomOffset();
        } else {
            pitch = f2;
        }
        return new float[]{yaw, pitch};
    }

    private long holdTime() {
        if (mc.thePlayer.isSprinting()) {
            return 710L;
        }
        if (!ScaffoldUtils.isMoving()) {
            return 460L;
        }
        return 110L;
    }

    private void fastScaffoldTick() {
        String mode = fastSetting.getValue();
        boolean moving = ScaffoldUtils.isMoving();
        boolean groundMoving = mc.thePlayer.onGround && moving;
        boolean can = canFastScaffold(mode);

        fastStrafeSpeed = 0.0;
        fastMotionMul = 1.0;

        if (!can) {
            if (fastEnabled) {
                fastEnabled = false;
                fastState = 0;
            }
            return;
        }
        if (!fastEnabled) {
            fastEnabled = true;
            fastState = 0;
            fastTicks = mc.thePlayer.ticksExisted;
        }

        switch (mode) {
            case "Constant_A":
                if (groundMoving) {
                    double d = 0.153 + ScaffoldUtils.perSpeedLevel(0.034);
                    if (ScaffoldUtils.speedLevel() == 0 && ScaffoldUtils.isDiagonal()) {
                        d *= 0.87;
                    }
                    fastStrafeSpeed = d;
                    fastMotionMul = fastMotion.getValue();
                }
                break;
            case "Constant_B":
                if (groundMoving) {
                    fastStrafeSpeed = 0.181;
                    fastMotionMul = fastMotion.getValue();
                }
                break;
            case "Keep_Y_A":
                if (groundMoving) {
                    if (fastState != 2) {
                        boolean newY = false;
                        if (mc.thePlayer.ticksExisted - fastTicks > 10) {
                            keptY = (int) Math.floor(mc.thePlayer.posY) - 1;
                            newY = true;
                        }
                        if (fastState == 0) {
                            double speed = !ScaffoldUtils.forwardHeld()
                                    ? (!newY ? 0.545 : 0.54)
                                    : (!newY ? 0.3 : 0.25);
                            mc.thePlayer.jump();
                            jumpTick = mc.thePlayer.ticksExisted;
                            fastStrafeSpeed = speed;
                        }
                    } else {
                        fastState = 0;
                    }
                    fastMotionMul = 0.95 * fastMotion.getValue();
                }
                break;
            default:
                break;
        }
    }

    private boolean canFastScaffold(String mode) {
        if (!active || "Disabled".equals(mode)) {
            return false;
        }
        if (ScaffoldUtils.jumpKeyDown()) {
            return false;
        }
        if (!ScaffoldUtils.isMoving() || mc.thePlayer.isSneaking()) {
            return false;
        }
        return true;
    }

    private boolean towerActive() {
        return active
                && !"None".equals(towerMode.getValue())
                && ScaffoldUtils.jumpKeyDown()
                && !mc.thePlayer.capabilities.isFlying
                && !mc.thePlayer.isRiding();
    }

    private void towerTick() {
        if (!towerActive()) {
            return;
        }
        if (!"Normal".equals(towerMode.getValue())) {
            return;
        }
        if (MoveUtils.getJumpEffect() != 0) {
            return;
        }
        if (!isScaffoldBlock(mc.thePlayer.getHeldItem())) {
            return;
        }
        if (mc.thePlayer.isInWater() || mc.thePlayer.isInLava()) {
            return;
        }
        if (mc.thePlayer.isSneaking()) {
            return;
        }
        if (!towerBelowOpen) {
            return;
        }

        mc.thePlayer.motionX = 0.0;
        mc.thePlayer.motionZ = 0.0;
        mc.thePlayer.motionY = 0.42;
        if (System.currentTimeMillis() - towerDownTime > 1500L) {
            mc.thePlayer.motionY = -0.28;
            towerDownTime = System.currentTimeMillis();
        }
    }

    private void doAutoSwap() {
        if (isScaffoldBlock(mc.thePlayer.getHeldItem())) {
            return;
        }
        int slot = findBlockSlot();
        if (slot == -1) {
            return;
        }
        if (swapBackSlot == -1) {
            swapBackSlot = mc.thePlayer.inventory.currentItem;
        }
        if (slot != mc.thePlayer.inventory.currentItem) {
            mc.thePlayer.inventory.currentItem = slot;
            swappedTo = slot;
            syncSlot();
        }
    }

    private void syncSlot() {
        if (mc.playerController != null) {
            ((IPlayerControllerMP) mc.playerController).oxygen$syncCurrentPlayItem();
        }
    }

    private int findBlockSlot() {
        for (int i = 0; i < 9; ++i) {
            ItemStack stack = mc.thePlayer.inventory.mainInventory[i];
            if (isScaffoldBlock(stack)) {
                return i;
            }
        }
        return -1;
    }

    private boolean isScaffoldBlock(ItemStack stack) {
        if (stack == null || stack.stackSize < 1 || !(stack.getItem() instanceof ItemBlock)) {
            return false;
        }
        return !blackList.containsBlock(((ItemBlock) stack.getItem()).getBlock());
    }

    private void stop() {
        if (!active) {
            restoreSlot();
            return;
        }
        active = false;
        keptY = -1;
        lastPlaced = null;
        aimPitch = 100.0f;
        aimPending = false;
        fastEnabled = false;
        fastState = 0;
        fastStrafeSpeed = 0.0;
        fastMotionMul = 1.0;
        sneakTicksLeft = 0;
        smoothSnap = false;
        applySneak(false);
        restoreSlot();
    }

    private void restoreSlot() {
        if (swapBackSlot != -1 && MinecraftWrapper.getPlayer() != null && mc.currentScreen == null
                && mc.thePlayer.inventory.currentItem == swappedTo) {
            mc.thePlayer.inventory.currentItem = swapBackSlot;
            syncSlot();
        }
        swapBackSlot = -1;
        swappedTo = -1;
    }

    private long sincePlace() {
        return Math.abs(System.currentTimeMillis() - placedAt);
    }

    private ScaffoldUtils.Precision precision() {
        switch (precisionSetting.getValue()) {
            case "Low":
                return ScaffoldUtils.Precision.Low;
            case "Medium":
                return ScaffoldUtils.Precision.Medium;
            case "VeryHigh":
                return ScaffoldUtils.Precision.VeryHigh;
            default:
                return ScaffoldUtils.Precision.High;
        }
    }

    private static float randomFloat(float a, float b) {
        return (float) ((double) a + (double) (b - a) * Math.random());
    }

    private static double randomBetween(double a, double b) {
        return a + (b - a) * Math.random();
    }
}
