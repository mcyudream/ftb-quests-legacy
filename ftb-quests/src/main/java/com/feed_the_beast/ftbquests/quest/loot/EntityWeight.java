package com.feed_the_beast.ftbquests.quest.loot;

import com.feed_the_beast.ftblib.lib.io.DataIn;
import com.feed_the_beast.ftblib.lib.io.DataOut;
import com.feed_the_beast.ftbquests.util.TrackedNBT;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.nbt.NBTTagCompound;

/**
 * @author LatvianModder
 */
public class EntityWeight
{
	private NBTTagCompound extensionData = new NBTTagCompound();
	public int passive = 0;
	public int monster = 0;
	public int boss = 0;

	public int getWeight(Entity entity)
	{
		if (!entity.isNonBoss())
		{
			return boss;
		}
		else if (entity instanceof IMob)
		{
			return monster;
		}

		return passive;
	}

	public void writeData(NBTTagCompound nbt)
	{
		TrackedNBT.mergeMissing(nbt, extensionData);
		nbt.setInteger("passive", passive);
		nbt.setInteger("monster", monster);
		nbt.setInteger("boss", boss);
	}

	public void readData(NBTTagCompound input)
	{
		TrackedNBT nbt = new TrackedNBT(input);
		passive = readWeight(nbt, "passive");
		monster = readWeight(nbt, "monster");
		boss = readWeight(nbt, "boss");
		extensionData = nbt.unknown();
	}

	private static int readWeight(TrackedNBT nbt, String key)
	{
		int weight = nbt.getInteger(key);
		// Consume both spellings so a preset setting a weight to 0 cannot revive an old alias.
		int legacy = nbt.getInteger("#" + key);
		return weight == 0 ? legacy : weight;
	}

	public void writeNetData(DataOut data)
	{
		data.writeNBT(extensionData);
		data.writeVarInt(passive);
		data.writeVarInt(monster);
		data.writeVarInt(boss);
	}

	public void readNetData(DataIn data)
	{
		extensionData = data.readNBT();
		passive = data.readVarInt();
		monster = data.readVarInt();
		boss = data.readVarInt();
	}
}
