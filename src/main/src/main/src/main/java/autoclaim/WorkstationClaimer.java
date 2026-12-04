package autoclaim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class WorkstationClaimer {
    private record Pending(ServerLevel level, BlockPos pos) {}
    private static final ArrayDeque<Pending> QUEUE = new ArrayDeque<>();
    private static final double RANGE = 3.0;

    private WorkstationClaimer() {}

    public static void queue(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (PoiTypes.forState(state).isPresent()) {
            QUEUE.add(new Pending(level, pos));
        }
    }

    public static void processPending() {
        Pending p;
        while ((p = QUEUE.poll()) != null) {
            try {
                tryClaim(p.level(), p.pos());
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private static void tryClaim(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Optional<Holder<PoiType>> poiOpt = PoiTypes.forState(state);
        if (poiOpt.isEmpty()) return;
        Holder<PoiType> poi = poiOpt.get();

        VillagerProfession profession = null;
        for (VillagerProfession candidate : BuiltInRegistries.VILLAGER_PROFESSION) {
            if (candidate.acquirableJobSite().test(poi)) {
                profession = candidate;
                break;
            }
        }
        if (profession == null) return;

        List<Villager> candidates = level.getEntitiesOfClass(
                Villager.class, new AABB(pos).inflate(RANGE),
                v -> v.isAlive() && !v.isBaby()
                        && v.getVillagerData().profession().is(VillagerProfession.NONE)
                        && v.getVillagerData().level() <= 1
                        && v.getBrain().getMemory(MemoryModuleType.JOB_SITE).isEmpty());
        if (candidates.isEmpty()) return;

        Villager villager = candidates.stream()
                .min(Comparator.comparingDouble(v -> v.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)))
                .get();

        PoiManager poiManager = level.getPoiManager();
        Optional<BlockPos> taken = poiManager.take(h -> h.equals(poi), (h, p) -> p.equals(pos), pos, 1);
        if (taken.isEmpty()) return;

        villager.getBrain().eraseMemory(MemoryModuleType.POTENTIAL_JOB_SITE);
        villager.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(level.dimension(), pos));
        level.broadcastEntityEvent(villager, (byte) 14);
        villager.setVillagerData(villager.getVillagerData()
                .withProfession(BuiltInRegistries.VILLAGER_PROFESSION.wrapAsHolder(profession)));
        villager.refreshBrain(level);
    }
}
