#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D BloomSampler;
uniform sampler2D DepthSampler;
uniform sampler2D LightSampler;
uniform mat4 ToWorld;
uniform vec3 CameraOffset;
uniform float LightScale; // screen pixels per pixel of LightSampler
uniform float PixelLight; // 1 when LightSampler holds a picture
uniform float Bloom;
uniform float Grading;

in vec2 texCoord;
in vec2 oneTexel;

out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);
const vec3 SHADOW_TINT = vec3(0.95, 0.99, 1.08);
const vec3 LIGHT_TINT = vec3(1.03, 1.00, 0.97);
// The blur spreads the light of small flames thin, this brings it back.
const float GLOW_GAIN = 3.0;
const float SATURATION = 1.12;
const float CONTRAST = 0.35;
const float MAX_LIGHT = 2.4; // both same as in pixel_light.fsh
const float PIXELS = 8.0;

// The light pixel this screen pixel belongs to. A step to the camera keeps it off the edge of the block.
vec3 lightPixelAt(ivec2 pixel) {
    vec2 uv = (vec2(pixel) + 0.5) / vec2(textureSize(DepthSampler, 0));
    vec4 p = ToWorld * vec4(vec3(uv, texelFetch(DepthSampler, pixel, 0).r) * 2.0 - 1.0, 1.0);
    return floor((p.xyz / p.w * 0.9995 + CameraOffset) * PIXELS);
}

// Light was calculated for every second or fourth pixel. Of the 4 around this one, take the one on the same light
// pixel: edges stay as sharp as at full size. Blending would blur them.
vec3 pixelLight() {
    ivec2 here = ivec2(gl_FragCoord.xy);
    if (texelFetch(DepthSampler, here, 0).r >= 1.0) return vec3(1.0);
    int scale = int(LightScale);
    ivec2 base = here / scale;
    ivec2 rest = here % scale;
    ivec2 closest = rest * 2 / scale; // tried first, it is usually the right one
    ivec2 last = textureSize(LightSampler, 0) - 1;
    ivec2 near[4];
    vec3 lights[4];
    for (int i = 0; i < 4; i++) {
        near[i] = min(base + sign(rest) * abs(closest - ivec2(i & 1, i >> 1)), last);
        lights[i] = texelFetch(LightSampler, near[i], 0).rgb;
    }
    // Most of the screen: without a difference there is nothing to choose, and no position to calculate.
    if (lights[0] == lights[1] && lights[0] == lights[2] && lights[0] == lights[3]) return lights[0] * MAX_LIGHT;

    vec3 own = lightPixelAt(here);
    float best = 1e9;
    vec3 light = vec3(1.0);
    for (int i = 0; i < 4; i++) {
        vec3 away = lightPixelAt(near[i] * scale) - own;
        float cost = dot(away, away);
        if (cost < best) {
            best = cost;
            light = lights[i] * MAX_LIGHT;
        }
        if (best < 0.5) break;
    }
    return light;
}

vec3 grade(vec3 color) {
    float luma = dot(color, LUMA);
    color = mix(vec3(luma), color, SATURATION);
    color *= mix(SHADOW_TINT, LIGHT_TINT, smoothstep(0.05, 0.6, luma));
    color = clamp(color, 0.0, 1.0);
    // Contrast only above the shadows, so dark rooms stay as readable as before.
    vec3 curve = color * color * (3.0 - 2.0 * color);
    return mix(color, max(color, curve), CONTRAST);
}

// Less than one 8 bit step of noise: hides the rings of a soft glow in the dark.
float dither() {
    return (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5) / 255.0;
}

void main() {
    vec3 color = texture(DiffuseSampler, texCoord).rgb;
    if (PixelLight > 0.5) color *= pixelLight();
    if (Bloom > 0.0) {
        vec3 glow = texture(BloomSampler, texCoord).rgb * Bloom * GLOW_GAIN;
        // Screen blend: never clips to white.
        color = 1.0 - (1.0 - color) * (1.0 - min(glow, vec3(1.0)));
    }
    if (Grading > 0.0) color = mix(color, grade(color), Grading);
    fragColor = vec4(color + dither(), 1.0);
}
