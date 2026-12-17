#version 120

// Entity glow halo, ported from NeoRaven's onyx_entity_glow.fsh.
// The mask texture holds the entity silhouettes (alpha = 1 inside).
// Silhouette pixels are discarded so the entity itself stays untouched;
// surrounding pixels gather coverage from 10 spokes x 4 rings to build a soft rim + haze.

uniform sampler2D mask;
uniform vec2 iResolution;
uniform vec2 texel;
uniform vec3 tint;
uniform float radius;
uniform float opacity;

void main() {
    vec2 uv = gl_FragCoord.xy / iResolution;
    if (texture2D(mask, uv).a > 0.5) discard;

    float haze = 0.0;
    float rim = 0.0;
    for (int spoke = 0; spoke < 10; ++spoke) {
        float angle = float(spoke) * 0.62831853;
        vec2 stepUV = vec2(cos(angle), sin(angle)) * texel;
        rim = max(rim, texture2D(mask, uv + stepUV * 1.5).a);
        for (int ring = 1; ring <= 4; ++ring) {
            float reach = float(ring) * 0.25;
            haze += texture2D(mask, uv + stepUV * radius * reach).a * (1.15 - reach);
        }
    }
    float alpha = min(0.96, rim * 0.55 + haze * 0.065) * opacity;
    if (alpha <= 0.002) discard;
    gl_FragColor = vec4(tint, alpha);
}
