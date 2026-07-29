package com.example.ui.gl

import android.opengl.GLES30
import java.lang.RuntimeException

/**
 * Encapsulates the GLSL Vertex and Fragment Shaders for the OpenGL ES 3.0 renderer.
 * Standardizes 2D orthographic projection coordinate mapping, matrix uniform binding,
 * and vertex attribute array layouts for the dungeon grid rendering engine.
 */
class GridOrthoShader {

    companion object {
        const val POSITION_LOCATION = 0
        const val COLOR_LOCATION = 1
        const val GRID_COORD_LOCATION = 2

        val VERTEX_SHADER_CODE = """
            #version 300 es
            
            // Input vertex attributes
            layout(location = 0) in vec3 aPosition;
            layout(location = 1) in vec4 aColor;
            layout(location = 2) in vec2 aGridCoord;
            
            // Matrix Uniforms for 2D Orthographic & View Projections
            uniform mat4 uOrthoMatrix;
            
            // Output attributes to fragment shader
            out vec4 vColor;
            out vec2 vGridCoord;
            
            void main() {
                vColor = aColor;
                vGridCoord = aGridCoord;
                
                // Transform 3D/2D grid position by 2D Orthographic Projection Matrix
                gl_Position = uOrthoMatrix * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        val FRAGMENT_SHADER_CODE = """
            #version 300 es
            precision mediump float;
            
            in vec4 vColor;
            in vec2 vGridCoord;
            
            out vec4 fragColor;
            
            void main() {
                // GLSL Fragment Shader: Renders color for grid cells and map tiles.
                // Applies color output with vertex color interpolation for wall vs floor differentiation.
                vec4 tileColor = vColor;
                
                fragColor = tileColor;
            }
        """.trimIndent()
    }

    var programHandle: Int = 0
        private set
    var orthoMatrixHandle: Int = -1
        private set

    fun initialize() {
        val vertShader = compileShader(GLES30.GL_VERTEX_SHADER, VERTEX_SHADER_CODE)
        val fragShader = compileShader(GLES30.GL_FRAGMENT_SHADER, FRAGMENT_SHADER_CODE)

        programHandle = GLES30.glCreateProgram().also { program ->
            GLES30.glAttachShader(program, vertShader)
            GLES30.glAttachShader(program, fragShader)
            
            // Explicitly bind attribute locations for standardized layout
            GLES30.glBindAttribLocation(program, POSITION_LOCATION, "aPosition")
            GLES30.glBindAttribLocation(program, COLOR_LOCATION, "aColor")
            GLES30.glBindAttribLocation(program, GRID_COORD_LOCATION, "aGridCoord")

            GLES30.glLinkProgram(program)

            val linkStatus = IntArray(1)
            GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linkStatus, 0)
            if (linkStatus[0] == 0) {
                val error = GLES30.glGetProgramInfoLog(program)
                GLES30.glDeleteProgram(program)
                throw RuntimeException("GLES30 Program Link Error: $error")
            }
        }

        orthoMatrixHandle = GLES30.glGetUniformLocation(programHandle, "uOrthoMatrix")
    }

    fun use() {
        if (programHandle != 0) {
            GLES30.glUseProgram(programHandle)
        }
    }

    fun setOrthoMatrix(matrix: FloatArray) {
        if (orthoMatrixHandle >= 0) {
            GLES30.glUniformMatrix4fv(orthoMatrixHandle, 1, false, matrix, 0)
        }
    }

    private fun compileShader(type: Int, shaderCode: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, shaderCode)
        GLES30.glCompileShader(shader)

        val compiled = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            GLES30.glDeleteShader(shader)
            throw RuntimeException("GLES30 Shader Compilation Error: $log")
        }
        return shader
    }

    fun cleanup() {
        if (programHandle != 0) {
            GLES30.glDeleteProgram(programHandle)
            programHandle = 0
        }
    }
}
