package com.franklin.projeto.game.render;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** Renderizador OpenGL ES 2.0 com chão quadriculado e câmera FPS. */
public class WorldRenderer implements GLSurfaceView.Renderer {
    private static final String VERTEX =
            "uniform mat4 uMvp; attribute vec3 aPosition; void main(){ gl_Position=uMvp*vec4(aPosition,1.0); }";
    private static final String FRAGMENT =
            "precision mediump float; uniform vec4 uColor; void main(){ gl_FragColor=uColor; }";

    private static final float WORLD_SIZE = 100f;
    private static final float GRID_STEP = 1f;
    private final float[] ground = {
            -WORLD_SIZE,0f,-WORLD_SIZE, WORLD_SIZE,0f,-WORLD_SIZE, -WORLD_SIZE,0f,WORLD_SIZE,
            -WORLD_SIZE,0f,WORLD_SIZE, WORLD_SIZE,0f,-WORLD_SIZE, WORLD_SIZE,0f,WORLD_SIZE
    };
    private final FloatBuffer groundVertices;
    private final FloatBuffer gridVertices;
    private final int gridVertexCount;
    private final float[] projection = new float[16], view = new float[16];
    private final float[] vp = new float[16], model = new float[16], mvp = new float[16];
    private int program, positionHandle, mvpHandle, colorHandle;
    private volatile float moveX, moveY, lookX, lookY;
    private float cameraX, cameraZ, yaw, pitch;

    public WorldRenderer() {
        groundVertices = makeBuffer(ground);
        int linesPerAxis = (int) (WORLD_SIZE * 2f / GRID_STEP) + 1;
        float[] grid = new float[linesPerAxis * 4 * 3 * 2];
        int p = 0;
        for (int i = 0; i < linesPerAxis; i++) {
            float v = -WORLD_SIZE + i * GRID_STEP;
            // Linhas paralelas aos eixos X e Z, ligeiramente acima do chão.
            grid[p++] = v; grid[p++] = 0.012f; grid[p++] = -WORLD_SIZE;
            grid[p++] = v; grid[p++] = 0.012f; grid[p++] = WORLD_SIZE;
            grid[p++] = -WORLD_SIZE; grid[p++] = 0.012f; grid[p++] = v;
            grid[p++] = WORLD_SIZE; grid[p++] = 0.012f; grid[p++] = v;
        }
        gridVertexCount = p / 3;
        gridVertices = makeBuffer(grid);
    }

    private FloatBuffer makeBuffer(float[] data) {
        FloatBuffer buffer = ByteBuffer.allocateDirect(data.length * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        buffer.put(data).position(0);
        return buffer;
    }

    /** x positivo = direita; y positivo = frente. */
    public void setMovement(float x, float y) { moveX = x; moveY = y; }

    /** Arrastar para a direita olha para a direita; arrastar para baixo olha para baixo. */
    public void look(float dx, float dy) {
        lookX += dx * 0.004f;
        lookY -= dy * 0.004f;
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
        Matrix.perspectiveM(projection, 0, 70f, (float) width / Math.max(1, height), 0.1f, 300f);
    }

    @Override public void onDrawFrame(GL10 gl) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        yaw += lookX;
        pitch = Math.max(-1.2f, Math.min(1.2f, pitch + lookY));
        lookX = lookY = 0f;

        float forwardX = (float) Math.sin(yaw);
        float forwardZ = (float) -Math.cos(yaw);
        float rightX = (float) Math.cos(yaw);
        float rightZ = (float) Math.sin(yaw);
        cameraX += (forwardX * moveY + rightX * moveX) * 0.12f;
        cameraZ += (forwardZ * moveY + rightZ * moveX) * 0.12f;

        Matrix.setLookAtM(view, 0, cameraX, 1.7f, cameraZ,
                cameraX + forwardX * (float) Math.cos(pitch),
                1.7f + (float) Math.sin(pitch),
                cameraZ + forwardZ * (float) Math.cos(pitch), 0f, 1f, 0f);
        Matrix.multiplyMM(vp, 0, projection, 0, view, 0);
        Matrix.setIdentityM(model, 0);
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);

        GLES20.glUseProgram(program);
        GLES20.glEnableVertexAttribArray(positionHandle);
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0);

        groundVertices.position(0);
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 12, groundVertices);
        GLES20.glUniform4f(colorHandle, 0.22f, 0.48f, 0.20f, 1f);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6);

        gridVertices.position(0);
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 12, gridVertices);
        GLES20.glUniform4f(colorHandle, 0.10f, 0.25f, 0.12f, 0.75f);
        GLES20.glLineWidth(1f);
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, gridVertexCount);

        GLES20.glDisableVertexAttribArray(positionHandle);
    }
}
