package com.feed_the_beast.ftbquests.quest.task;

import com.feed_the_beast.ftblib.lib.config.ConfigGroup;
import com.feed_the_beast.ftblib.lib.io.DataIn;
import com.feed_the_beast.ftblib.lib.io.DataOut;
import com.feed_the_beast.ftblib.lib.util.IWithID;
import com.feed_the_beast.ftblib.lib.util.misc.NameMap;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.QuestData;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.MapGenStructureData;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Discover a generated structure, independent of the existing player-built template task. */
public final class FindStructureTask extends Task
{
	public enum Target implements IWithID
	{
		NONE("none", ""),
		VILLAGE("village", "Village"),
		MINESHAFT("mineshaft", "Mineshaft"),
		STRONGHOLD("stronghold", "Stronghold"),
		NETHER_FORTRESS("nether_fortress", "Fortress"),
		WOODLAND_MANSION("woodland_mansion", "Mansion"),
		OCEAN_MONUMENT("ocean_monument", "Monument"),
		END_CITY("end_city", "EndCity"),
		DESERT_PYRAMID("desert_pyramid", "Temple", "TeDP"),
		JUNGLE_TEMPLE("jungle_temple", "Temple", "TeJP"),
		IGLOO("igloo", "Temple", "Iglu"),
		SWAMP_HUT("swamp_hut", "Temple", "TeSH");

		public static final NameMap<Target> NAMES = NameMap.createWithBaseTranslationKey(NONE, "ftbquests.find_structure", values());
		private final String id, generator, piece;

		Target(String id, String generator)
		{
			this(id, generator, "");
		}

		Target(String id, String generator, String piece)
		{
			this.id = id;
			this.generator = generator;
			this.piece = piece;
		}

		@Override
		public String getId()
		{
			return id;
		}

		public boolean contains(WorldServer world, BlockPos pos)
		{
			if (this == NONE || !world.isBlockLoaded(pos)) return false;
			if (piece.isEmpty() && world.getChunkProvider().isInsideStructure(world, generator, pos)) return true;
			if (this != VILLAGE && piece.isEmpty()) return false;

			// Village buildings can move vertically during population, while the start's bounding box
			// still covers their original height (especially apparent in superflat worlds).
			// The scattered features also share a generator; inspect the specific saved piece ID.
			if (!(world.getPerWorldStorage().getOrLoadData(MapGenStructureData.class, generator) instanceof MapGenStructureData saved)) return false;
			return containsSavedPiece(saved.getTagCompound(), pos);
		}

		boolean containsSavedPiece(NBTTagCompound starts, BlockPos pos)
		{
			if (this != VILLAGE && piece.isEmpty()) return false;
			// Village pieces start within 112 blocks of the origin; allow for the piece's own footprint.
			int radius = this == VILLAGE ? 10 : 2;
			int chunkX = pos.getX() >> 4;
			int chunkZ = pos.getZ() >> 4;
			for (int dx = -radius; dx <= radius; dx++)
			{
				for (int dz = -radius; dz <= radius; dz++)
				{
					String key = "[" + (chunkX + dx) + "," + (chunkZ + dz) + "]";
					if (!starts.hasKey(key, Constants.NBT.TAG_COMPOUND)) continue;
					NBTTagCompound start = starts.getCompoundTag(key);
					if (this == VILLAGE && !start.getBoolean("Valid")) continue;
					NBTTagList parts = start.getTagList("Children", Constants.NBT.TAG_COMPOUND);
					for (int i = 0; i < parts.tagCount(); i++)
					{
						NBTTagCompound part = parts.getCompoundTagAt(i);
						if (this == VILLAGE ? !part.hasKey("HPos", Constants.NBT.TAG_ANY_NUMERIC) || part.getInteger("HPos") < 0
								: !piece.equals(part.getString("id"))) continue;
						int[] box = part.getIntArray("BB");
						if (box.length == 6 && pos.getX() >= box[0] && pos.getX() <= box[3]
								&& pos.getY() >= box[1] && pos.getY() <= box[4]
								&& pos.getZ() >= box[2] && pos.getZ() <= box[5]) return true;
					}
				}
			}
			return false;
		}
	}

	public Target target = Target.NONE;

	public FindStructureTask(Quest quest)
	{
		super(quest);
	}

	@Override
	public TaskType getType()
	{
		return FTBQuestsTasks.FIND_STRUCTURE;
	}

	@Override
	public void writeData(NBTTagCompound nbt)
	{
		super.writeData(nbt);
		nbt.setString("structure", target.getId());
	}

	@Override
	public void readData(NBTTagCompound nbt)
	{
		super.readData(nbt);
		target = Target.NAMES.get(nbt.getString("structure"));
	}

	@Override
	public void writeNetData(DataOut out)
	{
		super.writeNetData(out);
		Target.NAMES.write(out, target);
	}

	@Override
	public void readNetData(DataIn in)
	{
		super.readNetData(in);
		target = Target.NAMES.read(in);
	}

	@Override
	@SideOnly(Side.CLIENT)
	public void getConfig(ConfigGroup config)
	{
		super.getConfig(config);
		config.addEnum("structure", () -> target, v -> target = v, Target.NAMES);
	}

	@Override
	public int autoSubmitOnPlayerTick()
	{
		return target == Target.NONE ? 0 : 20;
	}

	@Override
	public TaskData<FindStructureTask> createData(QuestData data)
	{
		return new BooleanTaskData<>(this, data)
		{
			@Override
			public boolean canSubmit(EntityPlayerMP player)
			{
				return !player.isSpectator() && target.contains(player.getServerWorld(), player.getPosition());
			}
		};
	}
}
