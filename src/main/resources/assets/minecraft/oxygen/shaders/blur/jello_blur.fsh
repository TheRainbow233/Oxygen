#version 120

// JelloBlur: separable box blur, single direction, uniform weights.
// Matches Sigma's jello_blur.fsh line by line. Alpha is forced to 1.0 so the
// panel opacity stays under the GUI's control.
//
// uniforms:
//   inTexture    source texture
//   iResolution  target buffer size in pixels
//   uTexel       one texel of the source, in normalized UV
//   uDir         blur direction: (1,0) horizontal / (0,1) vertical
//   uRadius      tap count per side
//
// GLSL 1.20 requires a constant loop bound, hence the fixed +-40; taps beyond
// uRadius are skipped. 40 must stay >= the engine's JELLO_MAX_RADIUS (35),
// otherwise raising the strength would silently weaken the blur.

uniform sampler2D inTexture;
uniform vec2 iResolution;
uniform vec2 uTexel;
uniform vec2 uDir;
uniform float uRadius;

void main() {
    vec2 uv = gl_FragCoord.xy / iResolution;
    vec2 stepv = uDir * uTexel;
    vec3 sum = vec3(0.0);
    float weight = 0.0;
    for (int i = -40; i <= 40; i++) {
        float o = float(i);
        if (abs(o) > uRadius) {
            continue;
        }
        sum += texture2D(inTexture, uv + stepv * o).rgb;
        weight += 1.0;
    }
    gl_FragColor = vec4(sum / max(weight, 1.0), 1.0);
}
