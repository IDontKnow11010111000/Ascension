package net.zic.ascension.api.ascension.core.ecs_entity;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SerializerHandler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class EcsEntitySerializerHandler implements SerializerHandler<EcsEntityHolder> {

    @Override
    public EcsEntityHolder read(ValueInput input, RegistryAccess access) {
        EcsEntityHolder holder = new EcsEntityHolder();

        // 1. Read unwound root EcsEntityInstances in preserved order
        ValueInput.ValueInputList ecsEntitiesInput = input.childrenListOrEmpty("ecsEntities");
        for (ValueInput ecsEntityInput : ecsEntitiesInput) {
            try {
                EcsEntityInstance instance = EcsEntityInstance.read(ecsEntityInput, access);
                if (instance != null) {
                    holder.addEcsEntity(instance);
                }
            } catch (Exception exception) {
                AscensionCraft.LOGGER.error("Error loading ecsEntity", exception);
            }
        }

        // 2. Read saved component snapshots for auto-added children & evolved entities
        Map<Identifier, EcsEntityInstance> childSnapshots = new HashMap<>();
        for (ValueInput childInput : input.childrenListOrEmpty("childEntityData")) {
            try {
                EcsEntityInstance snapshot = EcsEntityInstance.read(childInput, access);
                if (snapshot != null) {
                    childSnapshots.put(snapshot.getEcsEntityId(), snapshot);
                }
            } catch (Exception exception) {
                AscensionCraft.LOGGER.error("Error loading childEntityData entry", exception);
            }
        }
        holder.setPendingChildSnapshots(childSnapshots);

        // 3. Read player-chosen evolution history to replay during finishedLoading
        ValueInput.ValueInputList historyInput = input.childrenListOrEmpty("evolutionHistory");
        List<EcsEntityHolder.EvolutionRecord> pendingHistory = new ArrayList<>();
        for (ValueInput recordInput : historyInput) {
            try {
                String targetStr = recordInput.getStringOr("targetId", "");
                if (targetStr.isEmpty()) {
                    continue;
                }

                Identifier targetId = Identifier.tryParse(targetStr);
                if (targetId == null) {
                    AscensionCraft.LOGGER.warn("Skipping evolutionHistory entry with invalid targetId: '{}'",
                            targetStr);
                    continue;
                }

                Set<Identifier> consumedIds = new LinkedHashSet<>();
                boolean validRecord = true;
                for (ValueInput consumedEntry : recordInput.childrenListOrEmpty("consumedIds")) {
                    String idStr = consumedEntry.getStringOr("id", "");
                    if (idStr.isEmpty()) {
                        validRecord = false;
                        break;
                    }

                    Identifier parsedId = Identifier.tryParse(idStr);
                    if (parsedId == null) {
                        AscensionCraft.LOGGER.warn(
                                "Skipping evolutionHistory entry for '{}' due to invalid consumedId: '{}'",
                                targetId,
                                idStr);
                        validRecord = false;
                        break;
                    }

                    consumedIds.add(parsedId);
                }

                if (validRecord && !consumedIds.isEmpty()) {
                    pendingHistory.add(new EcsEntityHolder.EvolutionRecord(Set.copyOf(consumedIds), targetId));
                }
            } catch (Exception exception) {
                AscensionCraft.LOGGER.error("Error loading evolutionHistory entry", exception);
            }
        }
        holder.setPendingReplayEvolutions(pendingHistory);

        return holder;
    }

    @Override
    public void write(EcsEntityHolder writable, ValueOutput output, RegistryAccess access) {
        // 1. Unwind multi-evolutions and auto-granted children so only root entities
        // are persisted
        List<EcsEntityInstance> unwoundRoots = writable.getUnwoundRootEntities();

        ValueOutput.ValueOutputList ecsEntityOutputList = output.childrenList("ecsEntities");
        for (EcsEntityInstance instance : unwoundRoots) {
            ValueOutput childOut = ecsEntityOutputList.addChild();
            try {
                instance.write(childOut, access);
            } catch (Exception exception) {
                ecsEntityOutputList.discardLast();
                AscensionCraft.LOGGER.error("Error writing ecsEntity {}", instance.getEcsEntityId(), exception);
            }
        }

        // 2. Persist component data for auto-added children, pre-evolution children,
        // and evolved target entities so non-base components survive reload
        Set<Identifier> savedRootIds = unwoundRoots.stream()
                .map(EcsEntityInstance::getEcsEntityId)
                .collect(Collectors.toSet());

        Map<Identifier, EcsEntityInstance> extraDataToSave = new LinkedHashMap<>();
        for (Map.Entry<Identifier, EcsEntityInstance> entry : writable.getUnwoundArchive().entrySet()) {
            if (!savedRootIds.contains(entry.getKey())) {
                extraDataToSave.put(entry.getKey(), entry.getValue());
            }
        }
        for (EcsEntityInstance instance : writable.getSuspendedEntities()) {
            if (!savedRootIds.contains(instance.getEcsEntityId())) {
                extraDataToSave.put(instance.getEcsEntityId(), instance);
            }
        }
        for (EcsEntityInstance instance : writable.getEcsEntities()) {
            if (!savedRootIds.contains(instance.getEcsEntityId())) {
                extraDataToSave.put(instance.getEcsEntityId(), instance);
            }
        }

        ValueOutput.ValueOutputList childDataList = output.childrenList("childEntityData");
        for (EcsEntityInstance instance : extraDataToSave.values()) {
            ValueOutput childOut = childDataList.addChild();
            try {
                instance.write(childOut, access);
            } catch (Exception exception) {
                childDataList.discardLast();
                AscensionCraft.LOGGER.error("Error writing childEntityData {}", instance.getEcsEntityId(), exception);
            }
        }

        // 3. Persist player-chosen evolution steps so they can be replayed on load
        ValueOutput.ValueOutputList historyOutputList = output.childrenList("evolutionHistory");
        for (EcsEntityHolder.EvolutionRecord record : writable.getEvolutionHistory()) {
            if (record == null || record.targetId() == null || record.consumedIds() == null
                    || record.consumedIds().isEmpty()) {
                continue;
            }

            ValueOutput recordOut = historyOutputList.addChild();
            try {
                recordOut.putString("targetId", record.targetId().toString());

                ValueOutput.ValueOutputList consumedList = recordOut.childrenList("consumedIds");
                for (Identifier consumedId : record.consumedIds()) {
                    if (consumedId != null) {
                        consumedList.addChild().putString("id", consumedId.toString());
                    }
                }
            } catch (Exception exception) {
                historyOutputList.discardLast();
                AscensionCraft.LOGGER.error("Error writing evolutionHistory entry for {}", record.targetId(),
                        exception);
            }
        }
    }
}
