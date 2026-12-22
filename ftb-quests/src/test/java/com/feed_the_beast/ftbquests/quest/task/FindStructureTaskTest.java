package com.feed_the_beast.ftbquests.quest.task;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FindStructureTaskTest
{
    @Test void sameVanillaGeneratorDistinguishesItsPiecesAndChecksHeight()
    {
        NBTTagCompound piece = new NBTTagCompound();
        piece.setString("id", "TeJP");
        piece.setIntArray("BB", new int[]{-20, 63, 1, -9, 72, 12});
        NBTTagList children = new NBTTagList();
        children.appendTag(piece);
        NBTTagCompound start = new NBTTagCompound();
        start.setTag("Children", children);
        NBTTagCompound starts = new NBTTagCompound();
        starts.setTag("[-2,0]", start);
        assertTrue(FindStructureTask.Target.JUNGLE_TEMPLE.containsSavedPiece(starts, new BlockPos(-10, 66, 8)));
        assertFalse(FindStructureTask.Target.DESERT_PYRAMID.containsSavedPiece(starts, new BlockPos(-10, 66, 8)));
        assertFalse(FindStructureTask.Target.JUNGLE_TEMPLE.containsSavedPiece(starts, new BlockPos(-10, 73, 8)));
    }

    @Test void recognizesVillageBuildingAdjustedToTheTerrainAfterGeneration()
    {
        NBTTagCompound piece = new NBTTagCompound();
        piece.setString("id", "ViSH");
        piece.setIntArray("BB", new int[]{50, 4, 70, 63, 10, 82});
        NBTTagList children = new NBTTagList();
        children.appendTag(piece);
        NBTTagCompound start = new NBTTagCompound();
        start.setIntArray("BB", new int[]{0, 64, 0, 80, 80, 100});
        start.setTag("Children", children);
        NBTTagCompound starts = new NBTTagCompound();
        starts.setTag("[0,0]", start);
        BlockPos position = new BlockPos(60, 7, 78);
        assertFalse(FindStructureTask.Target.VILLAGE.containsSavedPiece(starts, position));
        start.setBoolean("Valid", true);
        piece.setInteger("HPos", -1);
        assertFalse(FindStructureTask.Target.VILLAGE.containsSavedPiece(starts, position));
        piece.setInteger("HPos", 4);
        assertTrue(FindStructureTask.Target.VILLAGE.containsSavedPiece(starts, position));
        assertFalse(FindStructureTask.Target.VILLAGE.containsSavedPiece(starts, position.up(50)));
    }
}
