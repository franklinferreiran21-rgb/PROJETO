package com.franklin.projeto;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class WorldRenderer implements GLSurfaceView.Renderer {
    private static final String VERTEX =
            "uniform mat4 uMvp; attribute vec3 aPosition; void main(){ gl_Position=uMvp*vec4(aPosition,1.0); }";
    private static final String FRAGMENT =
            "precision mediump float; uniform vec4 uColor; void main(){ gl_FragColor=uColor; }";

    // Plano inicial do cenário. A próxima etapa poderá substituir por terreno 3D e objetos.
    private final float[] ground = {
            -100f,0f,-100f, 100f,0f,-100f, -100f,0f,100f,
            -100f,0f,100f, 100f,0f,-100f, 100f,0f,100f
    };
    private FloatBuffer vertices;
    private int program, positionHandle, mvpHandle, colorHandle;
    private final float[] projection = new float[16];
    private final float[] view = new float[16];
    private final float[] vp = new float[16];
    private final float[] model = new float[16];
    private final float[] mvp = new float[16];
    private volatile float moveX, moveY, lookX, lookY;
    private float cameraX, cameraZ, yaw, pitch;

    public WorldRenderer() {
        vertices = ByteBuffer.allocateDirect(ground.length * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        vertices.put(ground).position(0);
    }

    public void setMovement(float x, float y) { moveX = x; moveY = y; }
    public void look(float dx, float dy) {
        lookX += dx * 0.004f;
        lookY += dy * 0.004f;
    }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glClearColor(0.48f, 0.72f, 0.90f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        int vs = compile(GLES20.GL_VERTEX_SHADER, VERTEX);
        int fs = compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT);
        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, vs);
        GLES20.glAttachShader(program, fs);
        GLES20.glLinkProgram(program);
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition");
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp");
        colorHandle = GLES20.glGetUniformLocation(program, "uColor");
    }

    private int compile(int type, String source) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, source);
        GLES20.glCompileShader(shader);
        return shader;
    }

    @Override public void onSurfaceChanged(GL10 gl, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
        float ratio = (float) width / Math.max(1, height);
        Matrix.perspectiveM(projection, 0, 70f, ratio, 0.1f, 300f);
    }

    @Override public void onDrawFrame(GL10 gl) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);

        yaw += lookX;
        pitch = Math.max(-1.2f, Math.min(1.2f, pitch + lookY));
        lookX = lookY = 0;

        float forwardX = (float) Math.sin(yaw);
        float forwardZ = (float) -Math.cos(yaw);
        cameraX += (forwardX * -moveY + (float)Math.cos(yaw) * moveX) * 0.12f;
        cameraZ += (forwardZ * -moveY + (float)Math.sin(yaw) * moveX) * 0.12f;

        Matrix.setLookAtM(view, 0,
                cameraX, 1.7f, cameraZ,
                cameraX + (float)Math.sin(yaw) * (float)Math.cos(pitch),
                1.7f + (float)Math.sin(pitch),
                cameraZ - (float)Math.cos(yaw) * (float)Math.cos(pitch),
                0f, 1f, 0f);
        Matrix.multiplyMM(vp, 0, projection, 0, view, 0);
        Matrix.setIdentityM(model, 0);
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);

        GLES20.glUseProgram(program);
        GLES20.glEnableVertexAttribArray(positionHandle);
        vertices.position(0);
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 12, vertices);
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0);
        GLES20.glUniform4f(colorHandle, 0.22f, 0.48f, 0.20f, 1f);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6);
        GLES20.glDisableVertexAttribArray(positionHandle);
    }
}
