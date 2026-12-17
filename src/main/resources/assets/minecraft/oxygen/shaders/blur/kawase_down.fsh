#version 120

// Kawase dual-filter, downsample stage.
// 5-tap cross with weights 4:1:1:1:1, normalized by 8.
//
// uniforms:
//   inTexture    source texture
//   iResolution  target buffer size in pixels
//   halfpixel    = 0.5 / target buffer size
//   offset       sampling offset, scaled by blur strength

uniform sampler2D inTexture;
uniform vec2 offset, halfpixel, iResolution;

void main() {
    vec2 uv = gl_FragCoord.xy / iResolution;
    vec4 sum = texture2D(inTexture, uv) * 4.0;
    sum += texture2D(inTexture, uv - halfpixel.xy * offset);
    sum += texture2D(inTexture, uv + halfpixel.xy * offset);
    sum += texture2D(inTexture, uv + vec2(halfpixel.x, -halfpixel.y) * offset);
    sum += texture2D(inTexture, uv - vec2(halfpixel.x, -halfpixel.y) * offset);
    gl_FragColor = vec4(sum.rgb * 0.125, 1.0);
}
