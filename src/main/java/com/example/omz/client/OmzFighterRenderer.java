package com.example.omz.client;

import com.example.omz.OmzMod;
import com.example.omz.anim.OmzAnimator;
import com.example.omz.anim.OmzModel;
import com.example.omz.entity.OmzFighterEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Renderer dos lutadores. Tambem desenha jogadores transformados (morph): por isso aceita qualquer
 * {@link LivingEntity}; o animador vem da entidade (lutador) ou de {@link MorphClient} (jogador).
 */
public class OmzFighterRenderer<T extends LivingEntity> extends EntityRenderer<T> {
    private static final Map<String, ResourceLocation> ARMOR_TEXTURES = new HashMap<>();
    private static final float SCALE = 1.5f;
    private static int reloadGeneration = 0;

    private final ResourceLocation texture;
    private final ResourceLocation modelFile;
    private final ItemInHandRenderer itemInHandRenderer;

    private OmzModel model;
    private OmzRig rig;
    private boolean loadFailed;
    private int loadedGeneration = -1;
    private float[] pose;
    private float[] tmpPose;
    private float[] skinMat;
    private float[] outPos;
    private float[] outNrm;
    private final float[] xf = new float[12];
    private final float[] nxf = new float[9];

    public OmzFighterRenderer(EntityRendererProvider.Context context, ResourceLocation texture,
                              ResourceLocation modelFile) {
        super(context);
        this.shadowRadius = 0.6f;
        this.texture = texture;
        this.modelFile = modelFile;
        this.itemInHandRenderer = context.getItemInHandRenderer();
    }

    public static void invalidate() {
        ++reloadGeneration;
    }

    private OmzModel getModel() {
        if (this.loadedGeneration != reloadGeneration) {
            this.loadedGeneration = reloadGeneration;
            this.model = null;
            this.rig = null;
            this.loadFailed = false;
        }
        if (this.model == null && !this.loadFailed) {
            try (InputStream in = Minecraft.getInstance().getResourceManager()
                    .getResource(this.modelFile).orElseThrow().open()) {
                OmzModel m = OmzModel.load(in);
                this.pose = new float[m.poseSize()];
                this.tmpPose = new float[m.poseSize()];
                this.skinMat = new float[m.boneCount * 12];
                this.outPos = new float[m.vertexCount * 3];
                this.outNrm = new float[m.vertexCount * 3];
                this.model = m;
                try {
                    this.rig = OmzRig.build(m);
                    if (this.rig == null) {
                        OmzMod.LOGGER.warn("{} nao tem os ossos esperados: armadura/itens desativados", this.modelFile);
                    }
                } catch (RuntimeException e) {
                    this.rig = null;
                    OmzMod.LOGGER.error("Falha ao montar o rig de equipamento de {}", this.modelFile, e);
                }
            } catch (IOException | RuntimeException e) {
                this.loadFailed = true;
                OmzMod.LOGGER.error("Could not load {}", this.modelFile, e);
            }
        }
        return this.model;
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return this.texture;
    }

    private OmzAnimator animatorOf(T entity) {
        if (entity instanceof OmzFighterEntity fighter) {
            return fighter.animator;
        }
        return MorphClient.animatorFor((Player) entity);
    }

    /** O renderer base so mostra nome com custom name; jogadores seguem a regra do vanilla (simplificada). */
    @Override
    protected boolean shouldShowName(T entity) {
        if (!(entity instanceof Player)) {
            return super.shouldShowName(entity);
        }
        Minecraft mc = Minecraft.getInstance();
        double maxDist = entity.isDiscrete() ? 32.0 : 64.0;
        return Minecraft.renderNames()
                && entity != mc.getCameraEntity()
                && !entity.isInvisibleTo(mc.player)
                && !entity.isVehicle()
                && this.entityRenderDispatcher.distanceToSqr(entity) < maxDist * maxDist;
    }

    @Override
    public void render(T entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        OmzModel m = this.getModel();
        if (m != null) {
            this.animatorOf(entity).buildPose(m, partialTick, this.pose, this.tmpPose);
            poseStack.pushPose();
            float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
            poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
            if (entity.deathTime > 0) {
                float f = ((float) entity.deathTime + partialTick - 1.0f) / 20.0f * 1.6f;
                f = Math.min(Mth.sqrt(f), 1.0f);
                poseStack.mulPose(Axis.ZP.rotationDegrees(f * 90.0f));
            }
            poseStack.scale(SCALE, SCALE, SCALE);
            PoseStack.Pose last = poseStack.last();
            Matrix4f mat = last.pose();
            Matrix3f nmat = last.normal();
            int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0f);
            VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(this.texture));
            this.xf[0] = mat.m00();
            this.xf[1] = mat.m10();
            this.xf[2] = mat.m20();
            this.xf[3] = mat.m30();
            this.xf[4] = mat.m01();
            this.xf[5] = mat.m11();
            this.xf[6] = mat.m21();
            this.xf[7] = mat.m31();
            this.xf[8] = mat.m02();
            this.xf[9] = mat.m12();
            this.xf[10] = mat.m22();
            this.xf[11] = mat.m32();
            this.nxf[0] = nmat.m00();
            this.nxf[1] = nmat.m10();
            this.nxf[2] = nmat.m20();
            this.nxf[3] = nmat.m01();
            this.nxf[4] = nmat.m11();
            this.nxf[5] = nmat.m21();
            this.nxf[6] = nmat.m02();
            this.nxf[7] = nmat.m12();
            this.nxf[8] = nmat.m22();
            m.skin(this.pose, this.skinMat, this.outPos, this.outNrm, this.xf, this.nxf);
            int[] idx = m.indices;
            float[] uv = m.uv;
            for (int i = 0; i < idx.length; i += 3) {
                int a = idx[i];
                int b = idx[i + 1];
                int c = idx[i + 2];
                this.put(vc, a, uv, overlay, packedLight);
                this.put(vc, b, uv, overlay, packedLight);
                this.put(vc, c, uv, overlay, packedLight);
                this.put(vc, c, uv, overlay, packedLight);
            }

            // Armadura e itens: desenhados no mesmo espaco do corpo (poseStack ainda com a escala 1.5).
            if (this.rig != null) {
                this.renderEquipment(entity, poseStack, buffer, packedLight, overlay);
            }
            poseStack.popPose();
        }
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private void put(VertexConsumer vc, int v, float[] uv, int overlay, int light) {
        vc.vertex(this.outPos[v * 3], this.outPos[v * 3 + 1], this.outPos[v * 3 + 2])
                .color(255, 255, 255, 255)
                .uv(uv[v * 2], uv[v * 2 + 1])
                .overlayCoords(overlay)
                .uv2(light)
                .normal(this.outNrm[v * 3], this.outNrm[v * 3 + 1], this.outNrm[v * 3 + 2])
                .endVertex();
    }

    // ------------------------------------------------------------------
    // Equipamento
    // ------------------------------------------------------------------

    private void renderEquipment(T entity, PoseStack ps, MultiBufferSource buffer, int light, int overlay) {
        this.renderArmor(entity, EquipmentSlot.HEAD, this.rig.helmet, false, ps, buffer, light, overlay);
        this.renderArmor(entity, EquipmentSlot.CHEST, this.rig.chest, false, ps, buffer, light, overlay);
        this.renderArmor(entity, EquipmentSlot.LEGS, this.rig.legs, true, ps, buffer, light, overlay);
        this.renderArmor(entity, EquipmentSlot.FEET, this.rig.feet, false, ps, buffer, light, overlay);

        boolean rightMain = entity.getMainArm() == HumanoidArm.RIGHT;
        this.renderHeld(entity, entity.getItemBySlot(EquipmentSlot.MAINHAND),
                rightMain ? this.rig.rightHand : this.rig.leftHand, !rightMain, ps, buffer, light);
        this.renderHeld(entity, entity.getItemBySlot(EquipmentSlot.OFFHAND),
                rightMain ? this.rig.leftHand : this.rig.rightHand, rightMain, ps, buffer, light);
    }

    private void renderArmor(T entity, EquipmentSlot slot, List<OmzRig.Seg> segs, boolean inner,
                             PoseStack ps, MultiBufferSource buffer, int light, int overlay) {
        ItemStack stack = entity.getItemBySlot(slot);
        if (!(stack.getItem() instanceof ArmorItem armor) || armor.getEquipmentSlot() != slot) {
            return;
        }
        boolean dyeable = armor instanceof DyeableLeatherItem;
        float r = 1.0f;
        float g = 1.0f;
        float b = 1.0f;
        if (dyeable) {
            int color = ((DyeableLeatherItem) armor).getColor(stack);
            r = (float) (color >> 16 & 0xFF) / 255.0f;
            g = (float) (color >> 8 & 0xFF) / 255.0f;
            b = (float) (color & 0xFF) / 255.0f;
        }
        this.drawArmorPass(entity, stack, armor, slot, inner, null, segs, r, g, b, ps, buffer, light, overlay);
        if (dyeable) {
            this.drawArmorPass(entity, stack, armor, slot, inner, "overlay", segs, 1.0f, 1.0f, 1.0f,
                    ps, buffer, light, overlay);
        }
    }

    private void drawArmorPass(T entity, ItemStack stack, ArmorItem armor, EquipmentSlot slot, boolean inner,
                               String type, List<OmzRig.Seg> segs, float r, float g, float b,
                               PoseStack ps, MultiBufferSource buffer, int light, int overlay) {
        ResourceLocation tex = this.armorTexture(entity, stack, armor, slot, inner, type);
        VertexConsumer vc = ItemRenderer.getArmorFoilBuffer(buffer, RenderType.armorCutoutNoCull(tex),
                false, stack.hasFoil());
        for (OmzRig.Seg seg : segs) {
            ps.pushPose();
            OmzRig.attachSeg(ps, this.skinMat, seg);
            seg.part(inner).render(ps, vc, light, overlay, r, g, b, 1.0f);
            ps.popPose();
        }
    }

    /** Mesma resolucao de textura do HumanoidArmorLayer vanilla (inclui texturas customizadas do Forge). */
    private ResourceLocation armorTexture(T entity, ItemStack stack, ArmorItem armor, EquipmentSlot slot,
                                          boolean inner, String type) {
        String name = armor.getMaterial().getName();
        String domain = "minecraft";
        int colon = name.indexOf(':');
        if (colon != -1) {
            domain = name.substring(0, colon);
            name = name.substring(colon + 1);
        }
        String path = String.format(Locale.ROOT, "%s:textures/models/armor/%s_layer_%d%s.png",
                domain, name, inner ? 2 : 1, type == null ? "" : "_" + type);
        String custom = stack.getItem().getArmorTexture(stack, entity, slot, type);
        if (custom != null) {
            path = custom;
        }
        return ARMOR_TEXTURES.computeIfAbsent(path, ResourceLocation::new);
    }

    private void renderHeld(T entity, ItemStack stack, OmzRig.Hand hand, boolean left,
                            PoseStack ps, MultiBufferSource buffer, int light) {
        if (stack.isEmpty() || hand == null) {
            return;
        }
        ps.pushPose();
        OmzRig.attachHand(ps, this.skinMat, hand);
        // Mesma sequencia do ItemInHandLayer vanilla; a origem aqui ja e a mao (nao o ombro),
        // entao recuamos os 10px (0.625) que o vanilla percorre ao longo do braco.
        ps.translate(0.0f, -0.625f, 0.0f);
        ps.mulPose(Axis.XP.rotationDegrees(-90.0f));
        ps.mulPose(Axis.YP.rotationDegrees(180.0f));
        ps.translate((left ? -1 : 1) / 16.0f, 0.125f, -0.625f);
        this.itemInHandRenderer.renderItem(entity, stack,
                left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                left, ps, buffer, light);
        ps.popPose();
    }
}
