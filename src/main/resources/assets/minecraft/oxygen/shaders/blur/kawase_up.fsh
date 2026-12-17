#version 120

// Kawase dual-filter, upsample stage.
// 8-tap diamond, corners weighted 2, normalized by 12.
// check / textureToCheck decide whether the source alpha is kept. This engine
// never binds textureToCheck and always passes check = 0, so alpha ends up 1.0.
//
// uniforms:
//   inTexture       source texture
//   textureToCheck  optional alpha reference texture (unused)
//   halfpixel       = 0.5 / target buffer size
//   offset          sampling offset, scaled by blur strength
//   iResolution     target buffer size in pixels
//   check           whether to keep the reference texture's alpha

uniform sampler2D inTexture, textureToCheck;
uniform vec2 halfpixel, offset, iResolution;
uniform int check;

void main() {
    vec2 uv = gl_FragCoord.xy / iResolution;
    vec4 sum = texture2D(inTexture, uv + vec2(-halfpixel.x * 2.0, 0.0) * offset);
    sum += texture2D(inTexture, uv + vec2(-halfpixel.x, halfpixel.y) * offset) * 2.0;
    sum += texture2D(inTexture, uv + vec2(0.0, halfpixel.y * 2.0) * offset);
    sum += texture2D(inTexture, uv + vec2(halfpixel.x, halfpixel.y) * offset) * 2.0;
    sum += texture2D(inTexture, uv + vec2(halfpixel.x * 2.0, 0.0) * offset);
    sum += texture2D(inTexture, uv + vec2(halfpixel.x, -halfpixel.y) * offset) * 2.0;
    sum += texture2D(inTexture, uv + vec2(0.0, -halfpixel.y * 2.0) * offset);
    sum += texture2D(inTexture, uv + vec2(-halfpixel.x, -halfpixel.y) * offset) * 2.0;
    vec4 average = sum / 12.0;
    gl_FragColor = vec4(average.rgb, mix(1.0, texture2D(textureToCheck, gl_TexCoord[0].st).a, check));
}
