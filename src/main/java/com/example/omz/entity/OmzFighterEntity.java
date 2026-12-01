package com.example.omz.entity;

import com.example.omz.anim.OmzAnimator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

import javax.annotation.Nullable;

public abstract class OmzFighterEntity extends Monster {
    public static final float SCALE = 1.5f;
    public static final float WIDTH = 0.90000004f;
    public static final float HEIGHT = 2.5500002f;

    public static final String ANIM_IDLE = "Idle_3";
    public static final String ANIM_WALK = "Walking";
    public static final String ANIM_RUN = "Running";
    public static final String ANIM_ATTACK = "Punch_Combo_1";
    public static final byte EVENT_ATTACK = 4;
    public static final int ATTACK_TOTAL_TICKS = 44;

    private static final int[] HIT_TICKS = new int[]{12, 27};
    private static final double HIT_REACH_SQR = 15.210000000000003;
    public static final float WALK_REF_SPEED = 0.0975f;
    public static final float RUN_REF_SPEED = 0.255f;
    public static final float MOVING_THRESHOLD = 0.01f;

    /** Ordem em que as pecas saem ao agachar + clicar com a mao vazia. */
    private static final EquipmentSlot[] UNEQUIP_ORDER = {
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private static final String TAG_BOSS_BAR = "OmzBossBar";

    public final OmzAnimator animator = new OmzAnimator();
    /** Boss bar com o nome do lutador; so e mostrada se a entidade nasceu de um ovo. */
    private final ServerBossEvent bossBar =
            new ServerBossEvent(this.getDisplayName(), this.bossBarColor(), BossEvent.BossBarOverlay.PROGRESS);
    private boolean hasBossBar;
    private float smoothedSpeed;
    private int attackTick = -1;
    private LivingEntity attackTarget;

    public OmzFighterEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // ------------------------------------------------------------------
    // Equipamento: clique direito com item = equipar; agachar + mao vazia = remover
    // ------------------------------------------------------------------

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return super.mobInteract(player, hand);
        }
        ItemStack held = player.getItemInHand(hand);
        boolean client = this.level().isClientSide;

        if (!held.isEmpty()) {
            if (!client) {
                this.equipFromPlayer(player, held);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (player.isShiftKeyDown() && this.hasAnyEquipment()) {
            if (!client) {
                this.unequipToPlayer(player);
            }
            return InteractionResult.sidedSuccess(client);
        }
        return super.mobInteract(player, hand);
    }

    private boolean hasAnyEquipment() {
        for (EquipmentSlot slot : UNEQUIP_ORDER) {
            if (!this.getItemBySlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private void equipFromPlayer(Player player, ItemStack held) {
        EquipmentSlot slot = Mob.getEquipmentSlotForItem(held);
        // Agachado com item comum na mao: vai para a mao secundaria.
        if (slot == EquipmentSlot.MAINHAND && player.isShiftKeyDown()) {
            slot = EquipmentSlot.OFFHAND;
        }
        ItemStack previous = this.getItemBySlot(slot).copy();

        ItemStack one = held.copy();
        one.setCount(1);
        this.setItemSlot(slot, one);
        this.setGuaranteedDrop(slot);
        this.setPersistenceRequired();
        this.playSound(SoundEvents.ARMOR_EQUIP_GENERIC, 1.0f, 1.0f);

        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        this.giveBack(player, previous);
    }

    private void unequipToPlayer(Player player) {
        for (EquipmentSlot slot : UNEQUIP_ORDER) {
            ItemStack stack = this.getItemBySlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack removed = stack.copy();
            this.setItemSlot(slot, ItemStack.EMPTY);
            this.playSound(SoundEvents.ARMOR_EQUIP_GENERIC, 1.0f, 0.8f);
            this.giveBack(player, removed);
            return;
        }
    }

    private void giveBack(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    // ------------------------------------------------------------------
    // Boss bar (apenas para entidades geradas pelo ovo)
    // ------------------------------------------------------------------

    /** Cor da barra; cada lutador sobrescreve. */
    protected BossEvent.BossBarColor bossBarColor() {
        return BossEvent.BossBarColor.WHITE;
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType reason, @Nullable SpawnGroupData spawnData,
                                        @Nullable CompoundTag dataTag) {
        if (reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.DISPENSER) {
            this.hasBossBar = true;
            this.bossBar.setName(this.getDisplayName());
            this.setPersistenceRequired(); // boss nao some por despawn
        }
        return super.finalizeSpawn(level, difficulty, reason, spawnData, dataTag);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        this.bossBar.setName(this.getDisplayName());
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (this.hasBossBar) {
            this.bossBar.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossBar.removePlayer(player);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.hasBossBar) {
            this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean(TAG_BOSS_BAR, this.hasBossBar);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.hasBossBar = tag.getBoolean(TAG_BOSS_BAR);
        this.bossBar.setName(this.getDisplayName());
    }

    // ------------------------------------------------------------------
    // Combate / animacao (inalterado)
    // ------------------------------------------------------------------

    @Override
    public boolean doHurtTarget(Entity target) {
        if (this.attackTick >= 0 || !(target instanceof LivingEntity living)) {
            return false;
        }
        this.attackTick = 0;
        this.attackTarget = living;
        this.level().broadcastEntityEvent(this, EVENT_ATTACK);
        return true;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) {
            this.clientAnimationTick();
        } else if (this.attackTick >= 0) {
            for (int hit : HIT_TICKS) {
                if (this.attackTick == hit && this.attackTarget != null && this.attackTarget.isAlive()
                        && this.distanceToSqr(this.attackTarget) <= HIT_REACH_SQR) {
                    super.doHurtTarget(this.attackTarget);
                }
            }
            if (++this.attackTick >= ATTACK_TOTAL_TICKS) {
                this.attackTick = -1;
                this.attackTarget = null;
            }
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_ATTACK) {
            this.animator.playOnce(ANIM_ATTACK, 2.2f);
        } else {
            super.handleEntityEvent(id);
        }
    }

    private void clientAnimationTick() {
        double dx = this.getX() - this.xo;
        double dz = this.getZ() - this.zo;
        float speed = (float) Math.sqrt(dx * dx + dz * dz);
        this.smoothedSpeed += (speed - this.smoothedSpeed) * 0.4f;
        if (this.smoothedSpeed > MOVING_THRESHOLD) {
            boolean run = this.isAggressive();
            float ref = run ? RUN_REF_SPEED : WALK_REF_SPEED;
            float rate = Math.max(0.5f, Math.min(1.8f, this.smoothedSpeed / ref));
            this.animator.setLoop(run ? ANIM_RUN : ANIM_WALK, rate);
        } else {
            this.animator.setLoop(ANIM_IDLE, 1.0f);
        }
        this.animator.tick();
    }
}
