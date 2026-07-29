package com.example.ui.gl

import android.opengl.Matrix

/**
 * 2D Orthographic Camera implementation for OpenGL ES 3.0 engine.
 * Controls 2D dungeon viewport projection, camera focus tracking, zoom scaling,
 * and manual panning transformations.
 */
class OrthographicCamera2D {

    val projectionMatrix = FloatArray(16)
    val viewMatrix = FloatArray(16)
    val mvpMatrix = FloatArray(16)

    var viewportWidth: Float = 800f
        private set
    var viewportHeight: Float = 600f
        private set

    // Focused world position target (e.g., player isometric coordinates)
    var focusX: Float = 0f
        private set
    var focusY: Float = 0f
        private set

    // Manual panning offsets (grid navigation)
    var panX: Float = 0f
        private set
    var panY: Float = 0f
        private set

    // Zoom scale factor (1.0f = default scale)
    var zoom: Float = 1.0f
        private set

    init {
        Matrix.setIdentityM(projectionMatrix, 0)
        Matrix.setIdentityM(viewMatrix, 0)
        Matrix.setIdentityM(mvpMatrix, 0)
    }

    /**
     * Updates screen viewport dimensions and recalculates projection matrix.
     */
    fun setViewport(width: Float, height: Float) {
        viewportWidth = width.coerceAtLeast(1f)
        viewportHeight = height.coerceAtLeast(1f)
        updateMatrices()
    }

    /**
     * Centers the camera target focus on world coordinates (x, y).
     */
    fun lookAt(worldX: Float, worldY: Float) {
        focusX = worldX
        focusY = worldY
        updateMatrices()
    }

    /**
     * Applies manual 2D pan delta offsets (dx, dy) for grid navigation.
     */
    fun panBy(dx: Float, dy: Float) {
        panX += dx
        panY += dy
        updateMatrices()
    }

    /**
     * Resets camera pan offset back to centered follow mode.
     */
    fun resetPan() {
        panX = 0f
        panY = 0f
        updateMatrices()
    }

    /**
     * Sets camera orthographic zoom scale.
     */
    fun setZoom(newZoom: Float) {
        zoom = newZoom.coerceIn(0.2f, 5.0f)
        updateMatrices()
    }

    /**
     * Calculates combined Projection and View matrices for GLES 3.0 pipeline.
     */
    fun updateMatrices() {
        // Orthographic projection mapping screen pixel coordinates (0,0) to (viewportWidth, viewportHeight)
        Matrix.orthoM(
            projectionMatrix, 0,
            0f, viewportWidth,
            viewportHeight, 0f,
            -100f, 100f
        )

        // View matrix setup
        Matrix.setIdentityM(viewMatrix, 0)

        val screenCenterX = viewportWidth / 2f
        val screenCenterY = viewportHeight / 2f

        // Translate view center + pan offsets, apply zoom scale, subtract world focus position
        Matrix.translateM(viewMatrix, 0, screenCenterX + panX, screenCenterY + panY, 0f)
        Matrix.scaleM(viewMatrix, 0, zoom, zoom, 1f)
        Matrix.translateM(viewMatrix, 0, -focusX, -focusY, 0f)

        // Combine MVP = Projection * View
        Matrix.multiplyMM(mvpMatrix, 0, projectionMatrix, 0, viewMatrix, 0)
    }
}
