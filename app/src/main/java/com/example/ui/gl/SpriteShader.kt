package com.example.ui.gl

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLUtils
import java.lang.RuntimeException

/**
 * GLSL Texture & Sprite Shader for OpenGL ES 3.0 pipeline.
 * Supports rendering 2D textured quads for character spritesets, map overlays,
 * and animated entities mapped using 2D orthographic projection.
 */
class SpriteShader {

    companion object {
        const val POSITION_LOCATION = 0
        const val TEX_COORD_LOCATION = 1
        const val COLOR_LOCATION = 2

        val VERTEX_SHADER_CODE = """
            #version 300 es
            
            layout(location = 0) in vec3 aPosition;
            layout(location = 1) in vec2 aTexCoord;
            layout(location = 2) in vec4 aColor;
            
            uniform mat4 uOrthoMatrix;
            
            out vec2 vTexCoord;
            out vec4 vColor;
            
            void main() {
                vTexCoord = aTexCoord;
                vColor = aColor;
                gl_Position = uOrthoMatrix * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        val FRAGMENT_SHADER_CODE = """
            #version 300 es
            precision mediump float;
            
            in vec2 vTexCoord;
            in vec4 vColor;
            
            uniform sampler2D uTexture;
            uniform bool uUseTexture;
            
            out vec4 fragColor;
            
            void main() {
                if (uUseTexture) {
                    vec4 texColor = texture(uTexture, vTexCoord);
                    // Filter out dark/black background pixels from raw sprite sheet
                    if (texColor.r < 0.12 && texColor.g < 0.12 && texColor.b < 0.12) {
                        discard;
                    }
                    fragColor = texColor * vColor;
                } else {
                    fragColor = vColor;
                }
            }
        """.trimIndent()

        /**
         * Loads a Bitmap drawable resource into a GLES 3.0 texture ID.
         */
        fun loadTexture(context: Context, resourceId: Int): Int {
            val textureIds = IntArray(1)
            GLES30.glGenTextures(1, textureIds, 0)
            if (textureIds[0] == 0) return 0

            val options = BitmapFactory.Options().apply { inScaled = false }
            val bitmap = BitmapFactory.decodeResource(context.resources, resourceId, options) ?: return 0

            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureIds[0])
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
            bitmap.recycle()

            return textureIds[0]
        }
    }

    var programHandle: Int = 0
        private set
    var orthoMatrixHandle: Int = -1
        private set
    var textureHandle: Int = -1
        private set
    var useTextureHandle: Int = -1
        private set

    fun initialize() {
        val vertShader = compileShader(GLES30.GL_VERTEX_SHADER, VERTEX_SHADER_CODE)
        val fragShader = compileShader(GLES30.GL_FRAGMENT_SHADER, FRAGMENT_SHADER_CODE)

        programHandle = GLES30.glCreateProgram().also { program ->
            GLES30.glAttachShader(program, vertShader)
            GLES30.glAttachShader(program, fragShader)

            GLES30.glBindAttribLocation(program, POSITION_LOCATION, "aPosition")
            GLES30.glBindAttribLocation(program, TEX_COORD_LOCATION, "aTexCoord")
            GLES30.glBindAttribLocation(program, COLOR_LOCATION, "aColor")

            GLES30.glLinkProgram(program)

            val linkStatus = IntArray(1)
            GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linkStatus, 0)
            if (linkStatus[0] == 0) {
                val error = GLES30.glGetProgramInfoLog(program)
                GLES30.glDeleteProgram(program)
                throw RuntimeException("SpriteShader Link Error: $error")
            }
        }

        orthoMatrixHandle = GLES30.glGetUniformLocation(programHandle, "uOrthoMatrix")
        textureHandle = GLES30.glGetUniformLocation(programHandle, "uTexture")
        useTextureHandle = GLES30.glGetUniformLocation(programHandle, "uUseTexture")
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

    fun setUseTexture(useTexture: Boolean) {
        if (useTextureHandle >= 0) {
            GLES30.glUniform1i(useTextureHandle, if (useTexture) 1 else 0)
        }
    }

    fun bindTexture(textureId: Int) {
        if (textureHandle >= 0 && textureId != 0) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureId)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
            GLES30.glUniform1i(textureHandle, 0)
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
            throw RuntimeException("SpriteShader Compilation Error: $log")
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
