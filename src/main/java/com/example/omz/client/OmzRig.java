package com.example.omz.client;

import com.example.omz.anim.OmzModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Encaixe de armaduras e itens no esqueleto mixamo dos lutadores.
 *
 * <p>Em vez de usar o HumanoidModel vanilla (proporcoes de blocos), cada peca da armadura vanilla
 * (cabeca, tronco, bracos, pernas) e recriada como caixas com os mesmos UVs das texturas de armadura
 * do Minecraft, e o tamanho de cada caixa e <b>medido na malha do personagem</b> (vertices dominados
 * pelos ossos daquela regiao). Bracos e pernas sao divididos em segmentos (superior/inferior/pe) para
 * acompanhar a dobra de cotovelo e joelho.
 *
 * <p>Convencao do espaco local de cada peca (igual ao vanilla): x = lado do corpo, y = para baixo
 * (ao longo do osso), z = para tras. As caixas usam as mesmas coordenadas em "pixels" do vanilla.
 */
public final class OmzRig {

    /** Escala dos itens na mao, em unidades do modelo por bloco. O renderer ja multiplica por 1.5. */
    public static final float ITEM_SCALE = 0.9f;
    /** Quanto o ponto de empunhadura avanca alem do osso da mao (unidades do modelo). */
    private static final float GRIP_OFFSET = 0.04f;

    /** Uma peca rigida de armadura presa a um osso. */
    public static final class Seg {
        final int bone;
        final float[] o;       // origem (topo/centro da caixa) no espaco bind
        final float[] x;       // eixo do lado
        final float[] d;       // eixo "para baixo" (ao longo do osso)
        final float[] z;       // eixo "para frente"
        final float sx, sy, sz; // unidades do modelo por pixel vanilla
        final ModelPart outer;  // deformacao 1.0 (capacete, peitoral, botas)
        final ModelPart inner;  // deformacao 0.5 (calcas)

        Seg(int bone, float[] o, float[] x, float[] d, float[] z, float sx, float sy, float sz,
            ModelPart outer, ModelPart inner) {
            this.bone = bone;
            this.o = o;
            this.x = x;
            this.d = d;
            this.z = z;
            this.sx = sx;
            this.sy = sy;
            this.sz = sz;
            this.outer = outer;
            this.inner = inner;
        }

        public ModelPart part(boolean innerLayer) {
            return innerLayer ? this.inner : this.outer;
        }
    }

    /** Referencial de uma mao, para segurar itens. */
    public static final class Hand {
        final int bone;
        final float[] o;
        final float[] x;
        final float[] d;
        final float[] z;

        Hand(int bone, float[] o, float[] x, float[] d, float[] z) {
            this.bone = bone;
            this.o = o;
            this.x = x;
            this.d = d;
            this.z = z;
        }
    }

    public final List<Seg> helmet = new ArrayList<>();
    public final List<Seg> chest = new ArrayList<>();
    public final List<Seg> legs = new ArrayList<>();
    public final List<Seg> feet = new ArrayList<>();
    public Hand leftHand;
    public Hand rightHand;

    private OmzRig() {
    }

    // ------------------------------------------------------------------
    // Construcao
    // ------------------------------------------------------------------

    /** Retorna null se o esqueleto nao tiver os ossos esperados. */
    public static OmzRig build(OmzModel m) {
        String[] required = {"Hips", "Spine1", "Neck", "Head",
                "LeftArm", "LeftForeArm", "LeftHand", "RightArm", "RightForeArm", "RightHand",
                "LeftUpLeg", "LeftLeg", "LeftFoot", "LeftToeBase",
                "RightUpLeg", "RightLeg", "RightFoot", "RightToeBase"};
        for (String name : required) {
            if (m.findBone(name) < 0) {
                return null;
            }
        }
        Builder b = new Builder(m);
        OmzRig rig = new OmzRig();

        // ---- cabeca (capacete)
        float[] head = b.pos("Head");
        float headTop = b.maxY(b.bones("Head"), head[1]);
        float headLen = Math.max(0.10f, headTop - head[1]);
        Seg headSeg = b.make(m.findBone("Head"), b.bones("Head"), head, new float[]{0, -1, 0}, headLen,
                -headLen - 0.03f, 0.03f, 8, 8, 8, 0, 0, false, true);
        rig.helmet.add(headSeg);

        // ---- tronco (peitoral e cintura das calcas)
        float[] neck = b.pos("Neck");
        float shoulderY = (b.pos("LeftArm")[1] + b.pos("RightArm")[1]) * 0.5f;
        float[] bodyTop = {neck[0], shoulderY + 0.03f, neck[2]};
        float bodyBottomY = b.pos("Hips")[1] - 0.03f;
        float bodyLen = Math.max(0.2f, bodyTop[1] - bodyBottomY);
        Seg body = b.make(m.findBone("Spine1"), b.bones("Hips", "Spine", "Spine1", "Spine2"), bodyTop,
                new float[]{0, -1, 0}, bodyLen, -0.02f, bodyLen + 0.02f, 8, 12, 4, 16, 16, false, false);
        rig.chest.add(body);
        rig.legs.add(body);

        // ---- bracos e pernas
        for (int side = 0; side < 2; side++) {
            boolean left = side == 0;
            String s = left ? "Left" : "Right";

            float[] a = b.pos(s + "Arm");
            float[] f = b.pos(s + "ForeArm");
            float[] h = b.pos(s + "Hand");
            float lenU = dist(a, f);
            float lenL = dist(f, h);
            float hU = 12f * lenU / (lenU + lenL);
            float hL = 12f - hU;
            Seg armU = b.make(m.findBone(s + "Arm"), b.bones(s + "Arm"), a, sub(f, a), lenU,
                    -0.03f, lenU + 0.02f, 4, hU, 4, 40, 16, left, false);
            Seg armL = b.make(m.findBone(s + "ForeArm"), b.bones(s + "ForeArm"), f, sub(h, f), lenL,
                    -0.02f, lenL + 0.02f, 4, hL, 4, 40, 16 + hU, left, false);
            rig.chest.add(armU);
            rig.chest.add(armL);

            float[] u = b.pos(s + "UpLeg");
            float[] k = b.pos(s + "Leg");
            float[] fo = b.pos(s + "Foot");
            float footMinY = b.minY(b.bones(s + "Foot", s + "ToeBase"), fo[1] - 0.15f);
            float footLen = Math.max(0.08f, fo[1] - footMinY);
            float legU = dist(u, k);
            float legL = dist(k, fo);
            float total = legU + legL + footLen;
            float pU = 12f * legU / total;
            float pL = 12f * legL / total;
            float pF = 12f - pU - pL;
            Seg upLeg = b.make(m.findBone(s + "UpLeg"), b.bones(s + "UpLeg"), u, sub(k, u), legU,
                    -0.03f, legU + 0.02f, 4, pU, 4, 0, 16, left, false);
            Seg lowLeg = b.make(m.findBone(s + "Leg"), b.bones(s + "Leg"), k, sub(fo, k), legL,
                    -0.02f, legL + 0.02f, 4, pL, 4, 0, 16 + pU, left, false);
            Seg foot = b.make(m.findBone(s + "Foot"), b.bones(s + "Foot", s + "ToeBase"), fo,
                    new float[]{0, -1, 0}, footLen, -0.03f, footLen + 0.02f, 4, pF, 4, 0, 16 + pU + pL,
                    left, false);
            rig.legs.add(upLeg);
            rig.legs.add(lowLeg);
            rig.legs.add(foot);
            rig.feet.add(upLeg);
            rig.feet.add(lowLeg);
            rig.feet.add(foot);

            // ---- referencial da mao
            float[] dir = normalize(sub(h, f));
            float[] ox = {h[0] + dir[0] * GRIP_OFFSET, h[1] + dir[1] * GRIP_OFFSET, h[2] + dir[2] * GRIP_OFFSET};
            float[] hx = new float[3];
            float[] hz = new float[3];
            basis(dir, hx, hz);
            Hand hand = new Hand(m.findBone(s + "Hand"), ox, hx, dir, hz);
            if (left) {
                rig.leftHand = hand;
            } else {
                rig.rightHand = hand;
            }
        }
        return rig;
    }

    private static final class Builder {
        final OmzModel m;
        final float[] bp;
        final int[] dom;

        Builder(OmzModel m) {
            this.m = m;
            this.bp = m.bindPositions();
            this.dom = m.dominantBones();
        }

        float[] pos(String bone) {
            int i = this.m.findBone(bone);
            return new float[]{this.bp[i * 3], this.bp[i * 3 + 1], this.bp[i * 3 + 2]};
        }

        int[] bones(String... names) {
            int[] out = new int[names.length];
            for (int i = 0; i < names.length; i++) {
                out[i] = this.m.findBone(names[i]);
            }
            return out;
        }

        boolean in(int[] set, int bone) {
            for (int s : set) {
                if (s == bone) {
                    return true;
                }
            }
            return false;
        }

        float maxY(int[] set, float fallback) {
            float best = Float.NEGATIVE_INFINITY;
            for (int v = 0; v < this.m.vertexCount; v++) {
                if (in(set, this.dom[v])) {
                    best = Math.max(best, this.m.pos[v * 3 + 1]);
                }
            }
            return best == Float.NEGATIVE_INFINITY ? fallback : best;
        }

        float minY(int[] set, float fallback) {
            float best = Float.POSITIVE_INFINITY;
            for (int v = 0; v < this.m.vertexCount; v++) {
                if (in(set, this.dom[v])) {
                    best = Math.min(best, this.m.pos[v * 3 + 1]);
                }
            }
            return best == Float.POSITIVE_INFINITY ? fallback : best;
        }

        /**
         * Cria um segmento.
         *
         * @param attach  osso que move o segmento
         * @param measure ossos cujos vertices definem largura/profundidade
         * @param j       ponto de origem (articulacao) no espaco bind
         * @param down    direcao "para baixo" do segmento (sera normalizada)
         * @param len     comprimento do segmento em unidades do modelo
         * @param hMin    janela de medicao ao longo de "down" (relativa a j)
         * @param hMax    idem
         * @param wPx     largura da caixa vanilla em pixels (x)
         * @param hPx     altura da caixa vanilla em pixels (y)
         * @param dPx     profundidade da caixa vanilla em pixels (z)
         * @param tu      offset U da textura de armadura
         * @param tv      offset V da textura de armadura
         * @param mirror  espelhar UV (lado esquerdo)
         * @param cubeUp  caixa sobe a partir de j (cabeca) em vez de descer
         */
        Seg make(int attach, int[] measure, float[] j, float[] down, float len, float hMin, float hMax,
                 float wPx, float hPx, float dPx, int tu, float tv, boolean mirror, boolean cubeUp) {
            float[] d = normalize(down);
            float[] x = new float[3];
            float[] z = new float[3];
            basis(d, x, z);

            float[] us = new float[this.m.vertexCount];
            float[] ws = new float[this.m.vertexCount];
            int n = 0;
            for (int v = 0; v < this.m.vertexCount; v++) {
                if (!in(measure, this.dom[v])) {
                    continue;
                }
                float qx = this.m.pos[v * 3] - j[0];
                float qy = this.m.pos[v * 3 + 1] - j[1];
                float qz = this.m.pos[v * 3 + 2] - j[2];
                float h = qx * d[0] + qy * d[1] + qz * d[2];
                if (h < hMin || h > hMax) {
                    continue;
                }
                us[n] = qx * x[0] + qy * x[1] + qz * x[2];
                ws[n] = qx * z[0] + qy * z[1] + qz * z[2];
                n++;
            }
            float uLo = -0.07f, uHi = 0.07f, wLo = -0.07f, wHi = 0.07f;
            if (n >= 20) {
                float[] ua = Arrays.copyOf(us, n);
                float[] wa = Arrays.copyOf(ws, n);
                Arrays.sort(ua);
                Arrays.sort(wa);
                // percentis 2%..98%: ignora vertices soltos (cabelo, franjas de roupa)
                uLo = ua[(int) (0.02f * (n - 1))];
                uHi = ua[(int) (0.98f * (n - 1))];
                wLo = wa[(int) (0.02f * (n - 1))];
                wHi = wa[(int) (0.98f * (n - 1))];
            }
            float width = Math.max(0.05f, uHi - uLo);
            float depth = Math.max(0.05f, wHi - wLo);
            float uc = (uHi + uLo) * 0.5f;
            float wc = (wHi + wLo) * 0.5f;
            float[] o = {j[0] + uc * x[0] + wc * z[0], j[1] + uc * x[1] + wc * z[1], j[2] + uc * x[2] + wc * z[2]};

            float sx = width / wPx;
            float sz = depth / dPx;
            float sy = len / hPx;
            ModelPart outer = cube(tu, tv, wPx, hPx, dPx, mirror, cubeUp, 1.0f);
            ModelPart inner = cube(tu, tv, wPx, hPx, dPx, mirror, cubeUp, 0.5f);
            return new Seg(attach, o, x, d, z, sx, sy, sz, outer, inner);
        }
    }

    /** Caixa centrada em x/z; y de 0 a h (para baixo) ou de -h a 0 (para cima). Textura 64x32 de armadura. */
    private static ModelPart cube(int tu, float tv, float w, float h, float d, boolean mirror, boolean up,
                                  float grow) {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("p",
                CubeListBuilder.create()
                        .texOffs(tu, Math.round(tv))
                        .mirror(mirror)
                        .addBox(-w * 0.5f, up ? -h : 0.0f, -d * 0.5f, w, h, d, new CubeDeformation(grow)),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32).bakeRoot().getChild("p");
    }

    // ------------------------------------------------------------------
    // Uso em tempo de render
    // ------------------------------------------------------------------

    /**
     * Multiplica a pose atual por (skin do osso) x (referencial local -> bind).
     * Mapeamento local->bind: p = o + x*sx*X + y*sy*D - z*sz*Z (y para baixo, z para tras, como no vanilla).
     */
    public static void attach(PoseStack stack, float[] skinMat, int bone,
                              float[] o, float[] x, float[] d, float[] z,
                              float sx, float sy, float sz) {
        int m = bone * 12;
        Matrix4f lin = new Matrix4f();
        Matrix3f nrm = new Matrix3f();
        float[][] cols = {
                {x[0] * sx, x[1] * sx, x[2] * sx},
                {d[0] * sy, d[1] * sy, d[2] * sy},
                {-z[0] * sz, -z[1] * sz, -z[2] * sz}
        };
        float[][] ncols = {
                {x[0], x[1], x[2]},
                {d[0], d[1], d[2]},
                {-z[0], -z[1], -z[2]}
        };
        for (int c = 0; c < 3; c++) {
            float[] v = cols[c];
            float lx = skinMat[m] * v[0] + skinMat[m + 1] * v[1] + skinMat[m + 2] * v[2];
            float ly = skinMat[m + 4] * v[0] + skinMat[m + 5] * v[1] + skinMat[m + 6] * v[2];
            float lz = skinMat[m + 8] * v[0] + skinMat[m + 9] * v[1] + skinMat[m + 10] * v[2];
            float[] nv = ncols[c];
            float nx = skinMat[m] * nv[0] + skinMat[m + 1] * nv[1] + skinMat[m + 2] * nv[2];
            float ny = skinMat[m + 4] * nv[0] + skinMat[m + 5] * nv[1] + skinMat[m + 6] * nv[2];
            float nz = skinMat[m + 8] * nv[0] + skinMat[m + 9] * nv[1] + skinMat[m + 10] * nv[2];
            switch (c) {
                case 0 -> {
                    lin.m00(lx).m01(ly).m02(lz);
                    nrm.m00(nx).m01(ny).m02(nz);
                }
                case 1 -> {
                    lin.m10(lx).m11(ly).m12(lz);
                    nrm.m10(nx).m11(ny).m12(nz);
                }
                default -> {
                    lin.m20(lx).m21(ly).m22(lz);
                    nrm.m20(nx).m21(ny).m22(nz);
                }
            }
        }
        float tx = skinMat[m] * o[0] + skinMat[m + 1] * o[1] + skinMat[m + 2] * o[2] + skinMat[m + 3];
        float ty = skinMat[m + 4] * o[0] + skinMat[m + 5] * o[1] + skinMat[m + 6] * o[2] + skinMat[m + 7];
        float tz = skinMat[m + 8] * o[0] + skinMat[m + 9] * o[1] + skinMat[m + 10] * o[2] + skinMat[m + 11];
        lin.m30(tx).m31(ty).m32(tz);

        PoseStack.Pose last = stack.last();
        last.pose().mul(lin);
        last.normal().mul(nrm);
    }

    public static void attachSeg(PoseStack stack, float[] skinMat, Seg s) {
        attach(stack, skinMat, s.bone, s.o, s.x, s.d, s.z, s.sx, s.sy, s.sz);
    }

    public static void attachHand(PoseStack stack, float[] skinMat, Hand h) {
        attach(stack, skinMat, h.bone, h.o, h.x, h.d, h.z, ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
    }

    // ------------------------------------------------------------------
    // Vetores
    // ------------------------------------------------------------------

    private static float[] sub(float[] a, float[] b) {
        return new float[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static float dist(float[] a, float[] b) {
        float dx = a[0] - b[0];
        float dy = a[1] - b[1];
        float dz = a[2] - b[2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static float[] normalize(float[] v) {
        float len = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        if (len < 1.0E-6f) {
            return new float[]{0, -1, 0};
        }
        return new float[]{v[0] / len, v[1] / len, v[2] / len};
    }

    /**
     * Dado "down" (unitario), preenche x (lado) e z (frente) ortogonais, com a frente do modelo em +Z.
     * Base destra: x = up x z.
     */
    private static void basis(float[] down, float[] x, float[] z) {
        float ux = -down[0];
        float uy = -down[1];
        float uz = -down[2];
        float dotUz = uz; // (0,0,1) . up
        float zx = -dotUz * ux;
        float zy = -dotUz * uy;
        float zz = 1.0f - dotUz * uz;
        float zl = (float) Math.sqrt(zx * zx + zy * zy + zz * zz);
        if (zl < 1.0E-6f) {
            zx = 0;
            zy = 0;
            zz = 1;
            zl = 1;
        }
        z[0] = zx / zl;
        z[1] = zy / zl;
        z[2] = zz / zl;
        x[0] = uy * z[2] - uz * z[1];
        x[1] = uz * z[0] - ux * z[2];
        x[2] = ux * z[1] - uy * z[0];
    }
}
