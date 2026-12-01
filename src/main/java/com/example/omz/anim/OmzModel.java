package com.example.omz.anim;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.IntStream;

public final class OmzModel {
    public final int boneCount;
    public final String[] boneNames;
    public final int[] boneParent;
    private final float[] invBind;
    public final int vertexCount;
    public final float[] pos;
    public final float[] nrm;
    public final float[] uv;
    private final int[] boneIdx;
    private final float[] weights;
    public final int[] indices;
    private final Map<String, Anim> anims = new LinkedHashMap<String, Anim>();
    private static final int CHUNK = 8192;

    public static OmzModel load(InputStream in) throws IOException {
        byte[] raw = in.readAllBytes();
        return new OmzModel(ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN));
    }

    private static String readString(ByteBuffer b) {
        int len = b.getShort() & 0xFFFF;
        byte[] s = new byte[len];
        b.get(s);
        return new String(s, StandardCharsets.UTF_8);
    }

    private OmzModel(ByteBuffer b) throws IOException {
        int j;
        int i;
        if (b.get() != 79 || b.get() != 77 || b.get() != 90 || b.get() != 49) {
            throw new IOException("Not an OMZ1 model file");
        }
        this.boneCount = b.getInt();
        this.vertexCount = b.getInt();
        int indexCount = b.getInt();
        int animCount = b.getInt();
        this.boneNames = new String[this.boneCount];
        this.boneParent = new int[this.boneCount];
        this.invBind = new float[this.boneCount * 16];
        for (i = 0; i < this.boneCount; ++i) {
            this.boneNames[i] = OmzModel.readString(b);
            this.boneParent[i] = b.getInt();
            for (j = 0; j < 16; ++j) {
                this.invBind[i * 16 + j] = b.getFloat();
            }
        }
        this.pos = new float[this.vertexCount * 3];
        this.nrm = new float[this.vertexCount * 3];
        this.uv = new float[this.vertexCount * 2];
        this.boneIdx = new int[this.vertexCount * 4];
        this.weights = new float[this.vertexCount * 4];
        for (int v = 0; v < this.vertexCount; ++v) {
            for (j = 0; j < 3; ++j) {
                this.pos[v * 3 + j] = b.getFloat();
            }
            for (j = 0; j < 3; ++j) {
                this.nrm[v * 3 + j] = b.getFloat();
            }
            for (j = 0; j < 2; ++j) {
                this.uv[v * 2 + j] = b.getFloat();
            }
            for (j = 0; j < 4; ++j) {
                this.boneIdx[v * 4 + j] = b.get() & 0xFF;
            }
            for (j = 0; j < 4; ++j) {
                this.weights[v * 4 + j] = b.getFloat();
            }
        }
        this.indices = new int[indexCount];
        for (i = 0; i < indexCount; ++i) {
            this.indices[i] = b.getInt();
        }
        for (int a = 0; a < animCount; ++a) {
            String name = OmzModel.readString(b);
            float fps = b.getFloat();
            int frames = b.getInt();
            float[] data = new float[frames * this.boneCount * 7];
            for (int i2 = 0; i2 < data.length; ++i2) {
                data[i2] = b.getFloat();
            }
            this.anims.put(name, new Anim(name, fps, frames, data));
        }
    }

    public Anim anim(String name) {
        Anim a = this.anims.get(name);
        if (a == null && !this.anims.isEmpty()) {
            a = this.anims.values().iterator().next();
        }
        return a;
    }

    public Iterable<String> animNames() {
        return this.anims.keySet();
    }

    private float[] bindPos;
    private int[] dominant;

    /** Posicao de cada osso na bind pose (espaco do modelo): 3 floats por osso. */
    public float[] bindPositions() {
        if (this.bindPos == null) {
            float[] out = new float[this.boneCount * 3];
            for (int i = 0; i < this.boneCount; ++i) {
                int o = i * 16;
                float tx = this.invBind[o + 3];
                float ty = this.invBind[o + 7];
                float tz = this.invBind[o + 11];
                for (int k = 0; k < 3; ++k) {
                    out[i * 3 + k] = -(this.invBind[o + k] * tx + this.invBind[o + 4 + k] * ty + this.invBind[o + 8 + k] * tz);
                }
            }
            this.bindPos = out;
        }
        return this.bindPos;
    }

    /** Osso com maior peso de cada vertice. */
    public int[] dominantBones() {
        if (this.dominant == null) {
            int[] out = new int[this.vertexCount];
            for (int v = 0; v < this.vertexCount; ++v) {
                int best = 0;
                float bw = -1.0f;
                for (int j = 0; j < 4; ++j) {
                    float w = this.weights[v * 4 + j];
                    if (!(w > bw)) continue;
                    bw = w;
                    best = this.boneIdx[v * 4 + j];
                }
                out[v] = best;
            }
            this.dominant = out;
        }
        return this.dominant;
    }

    /** Indice do osso pelo nome, com ou sem o prefixo "mixamorig:". -1 se nao existir. */
    public int findBone(String name) {
        for (int i = 0; i < this.boneCount; ++i) {
            String n = this.boneNames[i];
            if (!n.equals(name) && !n.equals("mixamorig:" + name)) continue;
            return i;
        }
        return -1;
    }

    public int poseSize() {
        return this.boneCount * 7;
    }

    public void samplePose(Anim a, float time, boolean loop, float[] outPose) {
        float t;
        if (a.duration <= 0.0f) {
            t = 0.0f;
        } else if (loop) {
            t = time % a.duration;
            if (t < 0.0f) {
                t += a.duration;
            }
        } else {
            t = Math.max(0.0f, Math.min(time, a.duration));
        }
        float f = t * a.fps;
        int i0 = (int)f;
        if (i0 > a.frames - 2) {
            i0 = Math.max(0, a.frames - 2);
        }
        float k = a.frames > 1 ? Math.min(1.0f, f - (float)i0) : 0.0f;
        int i1 = Math.min(i0 + 1, a.frames - 1);
        int o0 = i0 * this.boneCount * 7;
        int o1 = i1 * this.boneCount * 7;
        for (int bI = 0; bI < this.boneCount; ++bI) {
            int p = bI * 7;
            float ax = a.data[o0 + p];
            float bx = a.data[o1 + p];
            float ay = a.data[o0 + p + 1];
            float by = a.data[o1 + p + 1];
            float az = a.data[o0 + p + 2];
            float bz = a.data[o1 + p + 2];
            float aw = a.data[o0 + p + 3];
            float bw = a.data[o1 + p + 3];
            if (ax * bx + ay * by + az * bz + aw * bw < 0.0f) {
                bx = -bx;
                by = -by;
                bz = -bz;
                bw = -bw;
            }
            float qx = ax + (bx - ax) * k;
            float qy = ay + (by - ay) * k;
            float qz = az + (bz - az) * k;
            float qw = aw + (bw - aw) * k;
            float inv = 1.0f / (float)Math.sqrt(qx * qx + qy * qy + qz * qz + qw * qw);
            outPose[p] = qx * inv;
            outPose[p + 1] = qy * inv;
            outPose[p + 2] = qz * inv;
            outPose[p + 3] = qw * inv;
            for (int j = 4; j < 7; ++j) {
                outPose[p + j] = a.data[o0 + p + j] + (a.data[o1 + p + j] - a.data[o0 + p + j]) * k;
            }
        }
    }

    public void blendPoses(float[] from, float[] to, float w, float[] out) {
        for (int bI = 0; bI < this.boneCount; ++bI) {
            int p = bI * 7;
            float ax = from[p];
            float bx = to[p];
            float ay = from[p + 1];
            float by = to[p + 1];
            float az = from[p + 2];
            float bz = to[p + 2];
            float aw = from[p + 3];
            float bw = to[p + 3];
            if (ax * bx + ay * by + az * bz + aw * bw < 0.0f) {
                bx = -bx;
                by = -by;
                bz = -bz;
                bw = -bw;
            }
            float qx = ax + (bx - ax) * w;
            float qy = ay + (by - ay) * w;
            float qz = az + (bz - az) * w;
            float qw = aw + (bw - aw) * w;
            float inv = 1.0f / (float)Math.sqrt(qx * qx + qy * qy + qz * qz + qw * qw);
            float tx = from[p + 4] + (to[p + 4] - from[p + 4]) * w;
            float ty = from[p + 5] + (to[p + 5] - from[p + 5]) * w;
            float tz = from[p + 6] + (to[p + 6] - from[p + 6]) * w;
            out[p] = qx * inv;
            out[p + 1] = qy * inv;
            out[p + 2] = qz * inv;
            out[p + 3] = qw * inv;
            out[p + 4] = tx;
            out[p + 5] = ty;
            out[p + 6] = tz;
        }
    }

    public void skin(float[] pose, float[] skinMat, float[] outPos, float[] outNrm) {
        this.skin(pose, skinMat, outPos, outNrm, null, null);
    }

    public void skin(float[] pose, float[] skinMat, float[] outPos, float[] outNrm, float[] xf, float[] nxf) {
        for (int bI = 0; bI < this.boneCount; ++bI) {
            int p = bI * 7;
            float x = pose[p];
            float y = pose[p + 1];
            float z = pose[p + 2];
            float w = pose[p + 3];
            float tx = pose[p + 4];
            float ty = pose[p + 5];
            float tz = pose[p + 6];
            float r00 = 1.0f - 2.0f * (y * y + z * z);
            float r01 = 2.0f * (x * y - z * w);
            float r02 = 2.0f * (x * z + y * w);
            float r10 = 2.0f * (x * y + z * w);
            float r11 = 1.0f - 2.0f * (x * x + z * z);
            float r12 = 2.0f * (y * z - x * w);
            float r20 = 2.0f * (x * z - y * w);
            float r21 = 2.0f * (y * z + x * w);
            float r22 = 1.0f - 2.0f * (x * x + y * y);
            int ib = bI * 16;
            int m = bI * 12;
            for (int j = 0; j < 4; ++j) {
                float c0 = this.invBind[ib + j];
                float c1 = this.invBind[ib + 4 + j];
                float c2 = this.invBind[ib + 8 + j];
                skinMat[m + j] = r00 * c0 + r01 * c1 + r02 * c2;
                skinMat[m + 4 + j] = r10 * c0 + r11 * c1 + r12 * c2;
                skinMat[m + 8 + j] = r20 * c0 + r21 * c1 + r22 * c2;
            }
            int n = m + 3;
            skinMat[n] = skinMat[n] + tx;
            int n2 = m + 7;
            skinMat[n2] = skinMat[n2] + ty;
            int n3 = m + 11;
            skinMat[n3] = skinMat[n3] + tz;
        }
        IntStream.range(0, (this.vertexCount + 8192 - 1) / 8192).parallel().forEach(c -> this.skinRange(c * 8192, Math.min(this.vertexCount, (c + 1) * 8192), skinMat, outPos, outNrm, xf, nxf));
    }

    private void skinRange(int from, int to, float[] skinMat, float[] outPos, float[] outNrm, float[] xf, float[] nxf) {
        for (int v = from; v < to; ++v) {
            float px = this.pos[v * 3];
            float py = this.pos[v * 3 + 1];
            float pz = this.pos[v * 3 + 2];
            float nx = this.nrm[v * 3];
            float ny = this.nrm[v * 3 + 1];
            float nz = this.nrm[v * 3 + 2];
            float ox = 0.0f;
            float oy = 0.0f;
            float oz = 0.0f;
            float onx = 0.0f;
            float ony = 0.0f;
            float onz = 0.0f;
            for (int j = 0; j < 4; ++j) {
                float w = this.weights[v * 4 + j];
                if (w == 0.0f) continue;
                int m = this.boneIdx[v * 4 + j] * 12;
                ox += w * (skinMat[m] * px + skinMat[m + 1] * py + skinMat[m + 2] * pz + skinMat[m + 3]);
                oy += w * (skinMat[m + 4] * px + skinMat[m + 5] * py + skinMat[m + 6] * pz + skinMat[m + 7]);
                oz += w * (skinMat[m + 8] * px + skinMat[m + 9] * py + skinMat[m + 10] * pz + skinMat[m + 11]);
                onx += w * (skinMat[m] * nx + skinMat[m + 1] * ny + skinMat[m + 2] * nz);
                ony += w * (skinMat[m + 4] * nx + skinMat[m + 5] * ny + skinMat[m + 6] * nz);
                onz += w * (skinMat[m + 8] * nx + skinMat[m + 9] * ny + skinMat[m + 10] * nz);
            }
            float len = (float)Math.sqrt(onx * onx + ony * ony + onz * onz);
            if (len > 1.0E-6f) {
                onx /= len;
                ony /= len;
                onz /= len;
            }
            if (xf != null) {
                float x = ox;
                float y = oy;
                float z = oz;
                ox = xf[0] * x + xf[1] * y + xf[2] * z + xf[3];
                oy = xf[4] * x + xf[5] * y + xf[6] * z + xf[7];
                oz = xf[8] * x + xf[9] * y + xf[10] * z + xf[11];
                x = onx;
                y = ony;
                z = onz;
                onx = nxf[0] * x + nxf[1] * y + nxf[2] * z;
                ony = nxf[3] * x + nxf[4] * y + nxf[5] * z;
                onz = nxf[6] * x + nxf[7] * y + nxf[8] * z;
            }
            outPos[v * 3] = ox;
            outPos[v * 3 + 1] = oy;
            outPos[v * 3 + 2] = oz;
            outNrm[v * 3] = onx;
            outNrm[v * 3 + 1] = ony;
            outNrm[v * 3 + 2] = onz;
        }
    }

    public static final class Anim {
        public final String name;
        public final float fps;
        public final int frames;
        public final float[] data;
        public final float duration;

        Anim(String name, float fps, int frames, float[] data) {
            this.name = name;
            this.fps = fps;
            this.frames = frames;
            this.data = data;
            this.duration = (float)(frames - 1) / fps;
        }
    }
}

