package com.example.omz.entity;

import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

public class ChristalEntity extends OmzFighterEntity {
    public ChristalEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected BossEvent.BossBarColor bossBarColor() {
        return BossEvent.BossBarColor.PURPLE;
    }
}
