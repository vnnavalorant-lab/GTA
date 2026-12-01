package com.example.omz.registry;

import com.example.omz.block.PortalBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, "omz");

    public static final RegistryObject<Block> OMZ_PORTAL = portal("omz_portal");
    public static final RegistryObject<Block> CRYSTAL_PORTAL = portal("crystal_portal");
    public static final RegistryObject<Block> ROXY_PORTAL = portal("roxy_portal");
    public static final RegistryObject<Block> LILY_PORTAL = portal("lily_portal");

    private static RegistryObject<Block> portal(String name) {
        return BLOCKS.register(name, () -> new PortalBlock(BlockBehaviour.Properties.of()
                .strength(1.0f).sound(SoundType.GLASS).lightLevel(s -> 11).noOcclusion()
                .pushReaction(PushReaction.DESTROY)));
    }
}
