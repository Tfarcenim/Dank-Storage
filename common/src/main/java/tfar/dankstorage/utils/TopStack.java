package tfar.dankstorage.utils;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

public record TopStack(int slot,ItemStack stack) {

    public static final Codec<TopStack> CODEC = RecordCodecBuilder
            .create(instance -> instance
                    .group(Codec.INT.fieldOf("slot").forGetter(TopStack::slot),
                            SerializationHelper.LARGE_MAP_CODEC.fieldOf("stack")
                    .forGetter(TopStack::stack)).apply(instance,TopStack::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, TopStack> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT,TopStack::slot,
            SerializationHelper.LARGE_OPTIONAL_STREAM_CODEC,
            TopStack::stack,
            TopStack::new
    );
    
}
