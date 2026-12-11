package tfar.dankstorage.datagen;

import net.minecraft.advancements.criterion.StatePropertiesPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import tfar.dankstorage.block.DockBlock;
import tfar.dankstorage.init.ModBlocks;
import tfar.dankstorage.init.ModDataComponentTypes;
import tfar.dankstorage.init.ModItems;
import tfar.dankstorage.item.DankItem;

import java.util.List;
import java.util.Set;

public class ModBlockLoot extends BlockLootSubProvider {
    protected ModBlockLoot(HolderLookup.Provider pRegistries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), pRegistries);
    }

    @Override
    protected void generate() {
        add(ModBlocks.DOCK, LootTable.lootTable().withPool(LootPool.lootPool().add(
                this.applyExplosionCondition(ModBlocks.DOCK, LootItem.lootTableItem(ModBlocks.DOCK))))
                .withPool(makeDank(ModItems.DANKS.get("dank_1")))
                .withPool(makeDank(ModItems.DANKS.get("dank_2")))
                .withPool(makeDank(ModItems.DANKS.get("dank_3")))
                .withPool(makeDank(ModItems.DANKS.get("dank_4")))
                .withPool(makeDank(ModItems.DANKS.get("dank_5")))
                .withPool(makeDank(ModItems.DANKS.get("dank_6")))
                .withPool(makeDank(ModItems.DANKS.get("dank_7")))
        );
    }

    protected LootPool.Builder makeDank(DankItem dank) {
        return LootPool.lootPool().add(LootItem.lootTableItem(dank)
                .when(
                        LootItemBlockStatePropertyCondition.hasBlockStateProperties(ModBlocks.DOCK)
                                .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(DockBlock.TIER, dank.stats.ordinal()))
                )
                .apply(
                        CopyComponentsFunction.copyComponentsFromBlockEntity(LootContextParams.BLOCK_ENTITY)
                                .include(DataComponents.CUSTOM_NAME)
                                .include(ModDataComponentTypes.FREQUENCY)
                                .include(ModDataComponentTypes.PICKUP_MODE)
                                .include(ModDataComponentTypes.USE_TYPE)
                                .include(ModDataComponentTypes.OREDICT)
                )
        );
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return List.of(ModBlocks.DOCK);
    }
}
