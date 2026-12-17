package org.oxygen.utils;

import org.oxygen.utils.block.BlockUtils;
import org.oxygen.utils.rotation.Rotation;
import org.oxygen.utils.rotation.RotationUtils;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

public final class ScaffoldUtils {

    private static final Minecraft mc = Minecraft.getMinecraft();

    public enum Precision {
        Low(40.0f),
        Medium(20.0f),
        High(5.0f),
        VeryHigh(1.5f);

        public final float offsetYaw;

        Precision(float offsetYaw) {
            this.offsetYaw = offsetYaw;
        }

        public float getOffsetPitch(float pitch) {
            if (pitch > 75.0f) {
                return 1.0f;
            }
            if (pitch > 60.0f) {
                return 2.0f;
            }
            return 5.0f;
        }
    }

    private ScaffoldUtils() {
    }

    public static MovingObjectPosition rayTraceBlocks(double range, float yaw, float pitch) {
        Vec3 from = mc.thePlayer.getPositionEyes(1.0f);
        Vec3 dir = RotationUtils.getVectorForRotation(new Rotation(yaw, pitch));
        Vec3 to = from.addVector(dir.xCoord * range, dir.yCoord * range, dir.zCoord * range);
        return mc.theWorld.rayTraceBlocks(from, to, false, false, false);
    }

    public static MovingObjectPosition rayTraceBlock(BlockPos pos, EnumFacing facing, double range, float yaw, float pitch) {
        MovingObjectPosition hit = rayTraceBlocks(range, yaw, pitch);
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return null;
        }
        if (!samePos(hit.getBlockPos(), pos)) {
            return null;
        }
        if (facing != null && hit.sideHit != facing) {
            return null;
        }
        return hit;
    }

    public static float[] searchBlockRotation(BlockPos pos, EnumFacing facing, float offset, Precision precision,
                                              float airYaw, boolean playerYaw) {
        float bestYaw = 0.0f;
        float bestPitch = 0.0f;
        float base = playerYaw ? mc.thePlayer.rotationYaw : (mc.thePlayer.onGround ? movementAngle() : airYaw);
        float from = base + offset;
        float to = base + 170.0f;
        float reach = mc.playerController.getBlockReachDistance();
        float best = 360.0f;

        for (float yaw = from; yaw <= to; yaw += precision.offsetYaw) {
            float y = (float) ((double) yaw + (Math.random() - 0.5));
            for (float pitch = 90.0f; pitch > 30.0f; pitch -= precision.getOffsetPitch(pitch)) {
                float p = MathHelper.clamp_float((float) ((double) pitch + (Math.random() - 0.5)), -90.0f, 90.0f);
                MovingObjectPosition hit = rayTraceBlocks(reach, y, p);
                if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
                    continue;
                }
                if (facing != null && hit.sideHit != facing) {
                    continue;
                }
                BlockPos hitPos = hit.getBlockPos();
                if (!samePos(hitPos, pos)) {
                    continue;
                }
                if (!awayFromEdge((float) (hit.hitVec.yCoord - (double) hitPos.getY()))
                        || !awayFromEdge((float) (hit.hitVec.xCoord - (double) hitPos.getX()))
                        || !awayFromEdge((float) (hit.hitVec.zCoord - (double) hitPos.getZ()))) {
                    continue;
                }
                float diff = Math.abs(base - y);
                if (diff >= best) {
                    continue;
                }
                best = diff;
                bestYaw = y;
                bestPitch = p;
            }
        }

        if (best == 360.0f) {
            return null;
        }
        if (playerYaw && best > 70.0f) {
            return null;
        }
        return new float[]{bestYaw, bestPitch};
    }

    public static boolean awayFromEdge(float f) {
        return f == 0.0f || f == 1.0f || (f > 0.06 && f < 0.94);
    }

    public static float[] fixSensitivity(float yaw, float pitch, float lastYaw, float lastPitch) {
        float step = mc.gameSettings.mouseSensitivity * 0.6f + 0.2f;
        double d = (double) (step * step * step) * 1.2;
        float dy = (float) ((double) Math.round((yaw - lastYaw) / d) * d);
        float dp = (float) ((double) Math.round((pitch - lastPitch) / d) * d);
        return new float[]{lastYaw + dy, clampPitch(lastPitch + dp)};
    }

    public static float clampPitch(float pitch) {
        return MathHelper.clamp_float(pitch, -90.0f, 90.0f);
    }

    public static float randomOffset() {
        return (float) (Math.random() - 0.5);
    }

    public static float forwardInput() {
        float f = 0.0f;
        if (mc.gameSettings.keyBindForward.isKeyDown()) {
            f += 1.0f;
        }
        if (mc.gameSettings.keyBindBack.isKeyDown()) {
            f -= 1.0f;
        }
        return f;
    }

    public static float strafeInput() {
        float f = 0.0f;
        if (mc.gameSettings.keyBindLeft.isKeyDown()) {
            f += 1.0f;
        }
        if (mc.gameSettings.keyBindRight.isKeyDown()) {
            f -= 1.0f;
        }
        return f;
    }

    public static double inputAngle() {
        double d = Math.toDegrees(Math.atan2(strafeInput(), -forwardInput()));
        return (d + 360.0) % 360.0;
    }

    public static float movementAngle() {
        return mc.thePlayer.rotationYaw + (float) inputAngle();
    }

    public static boolean forwardHeld() {
        return forwardInput() > 0.0f;
    }

    public static boolean isDiagonal() {
        float f = Math.abs(mc.thePlayer.rotationYaw % 90.0f);
        return f > 10.0f && f < 80.0f || forwardInput() != 0.0f && strafeInput() != 0.0f;
    }

    public static boolean isMoving() {
        return forwardInput() != 0.0f || strafeInput() != 0.0f;
    }

    public static boolean jumpKeyDown() {
        return mc.gameSettings.keyBindJump.isKeyDown();
    }

    public static void multiplyMotion(double d) {
        mc.thePlayer.motionX *= d;
        mc.thePlayer.motionZ *= d;
    }

    public static void jump(double speed) {
        MoveUtils.strafe(speed);
        mc.thePlayer.jump();
    }

    public static int potionLevel(Potion potion) {
        PotionEffect effect = mc.thePlayer.getActivePotionEffect(potion);
        return effect == null ? 0 : effect.getAmplifier() + 1;
    }

    public static int speedLevel() {
        return potionLevel(Potion.moveSpeed);
    }

    public static double perSpeedLevel(double d) {
        return (double) speedLevel() * d;
    }

    public static BlockPos below(double d) {
        return new BlockPos(mc.thePlayer.posX, mc.thePlayer.posY - d, mc.thePlayer.posZ);
    }

    public static boolean samePos(BlockPos a, BlockPos b) {
        return a == b || a.getX() == b.getX() && a.getY() == b.getY() && a.getZ() == b.getZ();
    }

    public static boolean isAirBelow() {
        double x = mc.thePlayer.posX;
        double y = mc.thePlayer.posY;
        double z = mc.thePlayer.posZ;
        BlockPos pos = new BlockPos(x, y - (y % 1.0 == 0.0 ? 1 : 0), z);
        return mc.theWorld.isAirBlock(pos);
    }

    public static boolean nearEdge(double margin) {
        int x = MathHelper.floor_double(mc.thePlayer.posX);
        int y = MathHelper.floor_double(mc.thePlayer.posY - 0.01);
        int z = MathHelper.floor_double(mc.thePlayer.posZ);
        if (mc.theWorld.isAirBlock(new BlockPos(x, y, z))) {
            return true;
        }
        double fx = mc.thePlayer.posX - (double) x;
        double fz = mc.thePlayer.posZ - (double) z;
        return fx < margin && mc.theWorld.isAirBlock(new BlockPos(x - 1, y, z))
                || fx > 1.0 - margin && mc.theWorld.isAirBlock(new BlockPos(x + 1, y, z))
                || fz < margin && mc.theWorld.isAirBlock(new BlockPos(x, y, z - 1))
                || fz > 1.0 - margin && mc.theWorld.isAirBlock(new BlockPos(x, y, z + 1));
    }

    public static boolean canPlaceAgainst(BlockPos pos, java.util.Map<BlockPos, Long> placed, long sincePlace) {
        if (!placed.isEmpty() && !placed.containsKey(pos) && sincePlace < 250L) {
            for (BlockPos p : placed.keySet()) {
                if (mc.thePlayer.getDistanceSq(p) < 12.0) {
                    return false;
                }
            }
        }
        Block block = BlockUtils.getBlock(pos);
        return block != null && !BlockUtils.isReplaceable(pos) && !isInteractable(block);
    }

    public static boolean isInteractable(Block block) {
        if (block == null) {
            return false;
        }
        if (block.hasTileEntity() && block.getMaterial().isSolid()
                && !(block instanceof BlockFence) && !(block instanceof BlockFenceGate)) {
            return true;
        }
        if (block == Blocks.bed || block == Blocks.lever) {
            return true;
        }
        if (block instanceof BlockTrapDoor || block instanceof BlockFence || block instanceof BlockFenceGate) {
            return true;
        }
        if (!(block instanceof BlockDoor)) {
            return false;
        }
        return block != Blocks.iron_door;
    }

    public static void swing(boolean packetOnly) {
        if (packetOnly) {
            mc.thePlayer.sendQueue.addToSendQueue(new C0APacketAnimation());
        } else {
            mc.thePlayer.swingItem();
        }
    }

    public static void place(MovingObjectPosition hit, ItemStack itemStack) {
        mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, itemStack,
                hit.getBlockPos(), hit.sideHit, hit.hitVec);
    }
}
