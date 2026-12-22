package com.feed_the_beast.ftbquests.util;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.IFluidBlock;

import javax.annotation.Nullable;

/** A block trace that includes flowing liquids without looking through solid blocks or loading chunks. */
public final class ObservationRay
{
	private ObservationRay() {}

	@Nullable
	public static Fluid fluidFor(Block block)
	{
		if (block == Blocks.WATER || block == Blocks.FLOWING_WATER) return FluidRegistry.WATER;
		if (block == Blocks.LAVA || block == Blocks.FLOWING_LAVA) return FluidRegistry.LAVA;
		if (block instanceof IFluidBlock fluidBlock) return fluidBlock.getFluid();
		return FluidRegistry.lookupFluidForBlock(block);
	}

	public static RayMatcher.Data liquid(EntityPlayer player)
	{
		double reach = Math.min(16D, player.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue());
		if (!Double.isFinite(reach) || reach <= 0D) return RayMatcher.Data.EMPTY;
		Vec3d eye = player.getPositionEyes(1F);
		return liquid(player.world, eye, eye.add(player.getLookVec().scale(reach)));
	}

	public static RayMatcher.Data liquid(World world, Vec3d start, Vec3d end)
	{
		Vec3d delta = end.subtract(start);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(MathHelper.floor(start.x), MathHelper.floor(start.y), MathHelper.floor(start.z));
		int x = pos.getX(), y = pos.getY(), z = pos.getZ();
		int stepX = sign(delta.x), stepY = sign(delta.y), stepZ = sign(delta.z);
		double nextX = boundary(start.x, delta.x, x), nextY = boundary(start.y, delta.y, y), nextZ = boundary(start.z, delta.z, z);
		// A player ray spans at most 16 blocks; 64 cell visits also bound callers supplying their own segment.
		for (int visited = 0; visited < 64; visited++)
		{
			pos.setPos(x, y, z);
			if (!world.isBlockLoaded(pos)) break;
			IBlockState state = world.getBlockState(pos);
			Block block = state.getBlock();
			if (fluidFor(block) != null)
			{
				AxisAlignedBB volume = liquidVolume(world, pos, state);
				if (volume != null && (volume.contains(start) || volume.calculateIntercept(start, end) != null))
				{
					return RayMatcher.Data.get(state, null, null);
				}
			}
			else if (block.canCollideCheck(state, false) && state.collisionRayTrace(world, pos, start, end) != null)
			{
				break;
			}

			double next = Math.min(nextX, Math.min(nextY, nextZ));
			if (!(next <= 1D)) break;
			if (nextX == next) { x += stepX; nextX += 1D / Math.abs(delta.x); }
			if (nextY == next) { y += stepY; nextY += 1D / Math.abs(delta.y); }
			if (nextZ == next) { z += stepZ; nextZ += 1D / Math.abs(delta.z); }
		}
		return RayMatcher.Data.EMPTY;
	}

	private static int sign(double value)
	{
		return value < 0D ? -1 : value > 0D ? 1 : 0;
	}

	private static double boundary(double origin, double delta, int cell)
	{
		return delta == 0D ? Double.POSITIVE_INFINITY : ((delta > 0D ? cell + 1D : cell) - origin) / delta;
	}

	@Nullable
	private static AxisAlignedBB liquidVolume(World world, BlockPos pos, IBlockState state)
	{
		Block block = state.getBlock();
		double fill = 1D;
		if (block instanceof BlockLiquid)
		{
			BlockPos above = pos.up();
			if (!world.isBlockLoaded(above) || world.getBlockState(above).getMaterial() != state.getMaterial())
			{
				fill = 1D - BlockLiquid.getLiquidHeightPercent(state.getValue(BlockLiquid.LEVEL));
			}
		}
		else if (block instanceof IFluidBlock liquid)
		{
			fill = liquid.getFilledPercentage(world, pos);
		}

		if (!Double.isFinite(fill) || fill == 0D) return null;
		double height = Math.min(1D, Math.abs(fill));
		return new AxisAlignedBB(0D, fill < 0D ? 1D - height : 0D, 0D,
				1D, fill < 0D ? 1D : height, 1D).offset(pos);
	}
}
