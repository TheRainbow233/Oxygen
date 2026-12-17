#version 120

// Shared fixed-pipeline vertex shader (copied from blur/overlay.vsh).
// The fragment shader computes its own UV from gl_FragCoord / iResolution.

void main() {
    gl_TexCoord[0] = gl_MultiTexCoord0;
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
}
