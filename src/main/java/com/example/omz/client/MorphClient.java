package com.example.omz.client;

import com.example.omz.anim.OmzAnimator;
import com.example.omz.entity.OmzFighterEntity;
import com.example.omz.morph.MorphManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Lado cliente do morph: renderers dos lutadores e o estado de animacao de cada jogador. */
public final class MorphClient {
    /** Renderers dos lutadores, preenchidos em {@link ClientModEvents} (recriados a cada reload de recursos). */
    public static final Map<String, OmzFighterRenderer<?>> RENDERERS = new HashMap<>();

    /** Velocidade (blocos/tick) a partir da qual o jogador usa a animacao de corrida em vez da de andar. */
    private static final float RUN_SPEED = 0.17f;
    /** Quanto tempo (s) a animacao de soco segura as outras ao bater. */
    private static final float PUNCH_SECONDS = 1.2f;

    private static final Map<UUID, State> STATES = new HashMap<>();

    private MorphClient() {
    }

    private static final class State {
        final Player player;
        final OmzAnimator animator = new OmzAnimator();
        String applied = "";
        float smoothedSpeed;
        boolean wasSwinging;

        State(Player player) {
            this.player = player;
        }

        void tickAnimation() {
            Player p = this.player;
            if (p.swinging && !this.wasSwinging && !this.animator.isOneShotPlaying()) {
                this.animator.playOnce(OmzFighterEntity.ANIM_ATTACK, PUNCH_SECONDS);
            }
            this.wasSwinging = p.swinging;

            double dx = p.getX() - p.xo;
            double dz = p.getZ() - p.zo;
            float speed = (float) Math.sqrt(dx * dx + dz * dz);
            this.smoothedSpeed += (speed - this.smoothedSpeed) * 0.4f;
            if (this.smoothedSpeed > OmzFighterEntity.MOVING_THRESHOLD) {
                boolean run = p.isSprinting() || this.smoothedSpeed > RUN_SPEED;
                float ref = run ? OmzFighterEntity.RUN_REF_SPEED : OmzFighterEntity.WALK_REF_SPEED;
                float rate = Math.max(0.5f, Math.min(1.8f, this.smoothedSpeed / ref));
                this.animator.setLoop(run ? OmzFighterEntity.ANIM_RUN : OmzFighterEntity.ANIM_WALK, rate);
            } else {
                this.animator.setLoop(OmzFighterEntity.ANIM_IDLE, 1.0f);
            }
            this.animator.tick();
        }
    }

    /** Animador do jogador transformado (criado sob demanda). */
    public static OmzAnimator animatorFor(Player player) {
        State s = STATES.get(player.getUUID());
        if (s == null || s.player != player) {
            s = new State(player);
            STATES.put(player.getUUID(), s);
        }
        return s.animator;
    }

    /** Chamado 1x por tick de cliente. */
    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            STATES.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        Set<UUID> seen = new HashSet<>();
        for (Player p : mc.level.players()) {
            seen.add(p.getUUID());
            State s = STATES.get(p.getUUID());
            if (s == null || s.player != p) { // jogador novo, ou entidade nova (respawn / troca de dimensao)
                s = new State(p);
                STATES.put(p.getUUID(), s);
            }
            String id = MorphManager.get(p);
            String cur = id == null ? "" : id;
            if (!cur.equals(s.applied)) { // morph mudou: recalcula a hitbox
                s.applied = cur;
                p.refreshDimensions();
            }
            if (id == null) {
                s.wasSwinging = false;
            } else {
                s.tickAnimation();
            }
        }
        STATES.keySet().retainAll(seen);
    }

    static void reset() {
        STATES.clear();
        MorphManager.clearClient();
    }
}
