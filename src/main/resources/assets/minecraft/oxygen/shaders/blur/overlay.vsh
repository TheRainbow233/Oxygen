#version 120

// Shared fixed-pipeline vertex shader.
// The fragment shaders compute their own UV from gl_FragCoord / iResolution,
// so gl_TexCoord[0] is only passed through for compatibility with legacy quads.

void main() {
    gl_TexCoord[0] = gl_MultiTexCoord0;
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
}
