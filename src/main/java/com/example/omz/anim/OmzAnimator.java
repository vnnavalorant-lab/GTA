package com.example.omz.anim;

import com.example.omz.anim.OmzModel;

public final class OmzAnimator {
    public static final float TICK = 0.05f;
    public static final float BLEND_TIME = 0.2f;
    private String cur;
    private String prev;
    private float curT;
    private float prevT;
    private float rate = 1.0f;
    private float prevRate = 1.0f;
    private float blend = 1.0f;
    private boolean curLoop = true;
    private boolean prevLoop = true;
    private float oneShotLeft = 0.0f;

    public String current() {
        return this.cur;
    }

    public String previous() {
        return this.prev;
    }

    public boolean isOneShotPlaying() {
        return this.oneShotLeft > 0.0f;
    }

    public void setLoop(String name, float newRate) {
        if (this.oneShotLeft > 0.0f) {
            return;
        }
        if (!name.equals(this.cur)) {
            this.switchTo(name, true);
        }
        this.rate = newRate;
    }

    public void playOnce(String name, float lengthSeconds) {
        this.switchTo(name, false);
        this.rate = 1.0f;
        this.oneShotLeft = lengthSeconds;
    }

    private void switchTo(String name, boolean loop) {
        if (this.cur != null) {
            this.prev = this.cur;
            this.prevT = this.curT;
            this.prevRate = this.rate;
            this.prevLoop = this.curLoop;
            this.blend = 0.0f;
        }
        this.cur = name;
        this.curT = 0.0f;
        this.curLoop = loop;
    }

    public void tick() {
        this.curT += 0.05f * this.rate;
        if (this.prev != null) {
            this.prevT += 0.05f * this.prevRate;
            this.blend += 0.25f;
            if (this.blend >= 1.0f) {
                this.blend = 1.0f;
                this.prev = null;
            }
        }
        if (this.oneShotLeft > 0.0f) {
            this.oneShotLeft = Math.max(0.0f, this.oneShotLeft - 0.05f);
        }
    }

    public float currentTime(float partialTick) {
        return this.curT + partialTick * 0.05f * this.rate;
    }

    public float previousTime(float partialTick) {
        return this.prevT + partialTick * 0.05f * this.prevRate;
    }

    public float blendWeight(float partialTick) {
        return Math.min(1.0f, this.blend + partialTick * 0.05f / 0.2f);
    }

    public void buildPose(OmzModel model, float partialTick, float[] out, float[] tmp) {
        OmzModel.Anim p;
        OmzModel.Anim a = model.anim(this.cur != null ? this.cur : "Idle_3");
        if (a == null) {
            return;
        }
        model.samplePose(a, this.currentTime(partialTick), this.curLoop, out);
        if (this.prev != null && (p = model.anim(this.prev)) != null) {
            model.samplePose(p, this.previousTime(partialTick), this.prevLoop, tmp);
            model.blendPoses(tmp, out, this.blendWeight(partialTick), out);
        }
    }
}

