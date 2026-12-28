package com.terraviva.shelter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * Lê o mundo para a varredura de cômodos. O ar é barrado pelas faces cheias da forma de colisão, então portas, alçapões,
 * lajes e escadas funcionam sem tratamento próprio.
 */
final class LevelAirGrid implements AirGrid {
    /** Isolamento dos materiais fora do data map, próximo ao da pedra. */
    private static final float DEFAULT_INSULATION = 0.35F;

    private final ServerLevel level;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private @Nullable LevelChunk chunk;
    private long chunkKey;

    LevelAirGrid(ServerLevel level) {
        this.level = level;
    }

    @Override
    public boolean isLoaded(long pos) {
        return this.chunkAt(BlockPos.getX(pos), BlockPos.getZ(pos)) != null;
    }

    @Override
    public boolean flows(long from, Direction direction) {
        return !this.blocks(from, direction) && !this.blocks(BlockPos.offset(from, direction), direction.getOpposite());
    }

    @Override
    public boolean seesSky(long pos) {
        int x = BlockPos.getX(pos);
        int z = BlockPos.getZ(pos);
        @Nullable LevelChunk target = this.chunkAt(x, z);
        return this.level.dimensionType().hasSkyLight() && target != null
                && BlockPos.getY(pos) > target.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
    }

    @Override
    public double insulation(long from, Direction direction) {
        long next = BlockPos.offset(from, direction);
        BlockState barrier = this.stateAt(this.blocks(next, direction.getOpposite()) ? next : from);
        @Nullable Float value = barrier.typeHolder().getData(Shelters.INSULATION);
        return value == null ? DEFAULT_INSULATION : value;
    }

    @Override
    public @Nullable ThermalBlock thermalBlock(long pos) {
        return ThermalBlock.of(this.stateAt(pos));
    }

    /** Se o bloco da posição ocupa por inteiro a face indicada. */
    private boolean blocks(long pos, Direction face) {
        BlockState state = this.stateAt(pos);
        if (state.isAir()) {
            return false;
        }
        this.cursor.set(pos);
        if (state.isCollisionShapeFullBlock(this.level, this.cursor) || state.is(Shelters.AIRTIGHT)) {
            return true;
        }
        return Block.isFaceFull(state.getCollisionShape(this.level, this.cursor), face);
    }

    private BlockState stateAt(long pos) {
        @Nullable LevelChunk target = this.chunkAt(BlockPos.getX(pos), BlockPos.getZ(pos));
        return target == null ? Blocks.VOID_AIR.defaultBlockState() : target.getBlockState(this.cursor.set(pos));
    }

    /** Guarda o último chunk, porque consultas seguidas quase sempre caem no mesmo. */
    private @Nullable LevelChunk chunkAt(int x, int z) {
        int chunkX = SectionPos.blockToSectionCoord(x);
        int chunkZ = SectionPos.blockToSectionCoord(z);
        long key = (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL;
        if (this.chunk == null || this.chunkKey != key) {
            this.chunk = this.level.getChunkSource().getChunkNow(chunkX, chunkZ);
            this.chunkKey = key;
        }
        return this.chunk;
    }
}
