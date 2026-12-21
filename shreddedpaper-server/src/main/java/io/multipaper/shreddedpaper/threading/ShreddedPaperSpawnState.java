package io.multipaper.shreddedpaper.threading;

import com.mojang.logging.LogUtils;
import io.multipaper.shreddedpaper.ShreddedPaper;
import io.multipaper.shreddedpaper.region.LevelChunkRegion;
import io.multipaper.shreddedpaper.region.RegionPos;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.PotentialCalculator;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.LevelChunk;
import org.slf4j.Logger;

import javax.annotation.Nullable;

/**
 * Regionalised {@code NaturalSpawner.SpawnState}. Only works if paper's per-player-mob-spawns is set to true.
 */
public class ShreddedPaperSpawnState extends NaturalSpawner.SpawnState {

    private static final Logger LOGGER = LogUtils.getLogger();

    private final ServerLevel level;

    public ShreddedPaperSpawnState(final ServerLevel level, final int chunkCount) {
        super(
                chunkCount,
                new Object2IntOpenHashMap<>(),
                new PotentialCalculator(),
                null
        );
        this.level = level;
    }

    public void tickPerPlayerSpawns(final RegionPos regionPos) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                this.tickPerPlayerSpawns(this.level.getChunkSource().tickingRegions.get(regionPos.add(x, z)));
            }
        }
    }

    private void tickPerPlayerSpawns(@Nullable final LevelChunkRegion region) {
        if (region == null || !region.shouldTickPerPlayerSpawns()) return;

        region.forEachTrackedEntity(entity -> {
            // Copied from NaturalSpawner.createState
            if (!(entity instanceof Mob mob && (mob.isPersistenceRequired() || mob.requiresCustomPersistence()))) {
                MobCategory category = entity.getType().getCategory();
                if (category != MobCategory.MISC) {
                    // Paper start - Only count natural spawns
                    if (!entity.level().paperConfig().entities.spawning.countAllMobsForSpawning &&
                            !(entity.spawnReason == org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.NATURAL ||
                                    entity.spawnReason == org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CHUNK_GEN)) {
                        return;
                    }
                    // Paper end - Only count natural spawns
                    this.level.getChunkSource().chunkMap.updatePlayerMobTypeMap(entity);
                }
            }
        });
    }

    public void tickPotentialCharge(final RegionPos regionPos) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                this.tickPotentialCharge(this.level.getChunkSource().tickingRegions.get(regionPos.add(x, z)));
            }
        }
    }

    // Potential charges aren't used in all biomes. Separate them out from the per player spawn counts, and lazily
    // calculate them only when needed
    private void tickPotentialCharge(@Nullable final LevelChunkRegion region) {
        if (region == null || !region.shouldTickPotentialCharges()) return;

        region.forEachTrackedEntity(entity -> {
            // Copied from NaturalSpawner.createState
            if (!(entity instanceof Mob mob && (mob.isPersistenceRequired() || mob.requiresCustomPersistence()))) {
                MobCategory category = entity.getType().getCategory();
                if (category != MobCategory.MISC) {
                    // Paper start - Only count natural spawns
                    if (!entity.level().paperConfig().entities.spawning.countAllMobsForSpawning &&
                            !(entity.spawnReason == org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.NATURAL ||
                                    entity.spawnReason == org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CHUNK_GEN)) {
                        return;
                    }
                    // Paper end - Only count natural spawns
                    BlockPos pos = entity.blockPosition();
                    final LevelChunk chunk = this.level.getChunkIfLoaded(pos);
                    if (chunk != null) {
                        MobSpawnSettings naturalMobSpawns = level.environmentAttributes().getValue(EnvironmentAttributes.NATURAL_MOB_SPAWNS, pos);
                        MobSpawnSettings.MobSpawnCost mobSpawnCost = naturalMobSpawns.getMobSpawnCost(entity.getType());
                        if (mobSpawnCost != null) {
                            spawnPotential.addCharge(entity.blockPosition(), mobSpawnCost.charge());
                        }
                    }
                }
            }
        });
    }

}
