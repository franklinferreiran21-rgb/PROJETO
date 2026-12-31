package com.franklin.projeto;

import android.content.Context;
import android.opengl.GLSurfaceView;

public class GameSurface extends GLSurfaceView {
    private final WorldRenderer renderer;

    public GameSurface(Context context) {
        super(context);
        setEGLContextClientVersion(2);
        renderer = new WorldRenderer();
        setRenderer(renderer);
        setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
    }

    public void setMovement(float x, float y) {
        renderer.setMovement(x, y);
    }

    public void look(float dx, float dy) {
        renderer.look(dx, dy);
    }
}
