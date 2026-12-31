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
const float OFF_FACE = 0.2;  // in screen pixels, more than this is another face
const float OTHER_FACE = 1e4;
const float WRONG_SIDE = 5e3;

// The game stretches block textures by 4 pixels of the texture atlas (1024 wide), to hide seams. The light pixels
// follow, or they would end one screen pixel beside the texture pixels when seen from near.
const float STRETCH = 4.0 / 1024.0;

vec3 onTexture(vec3 p) {
    return p + (0.5 - fract(p)) * STRETCH;
}

vec3 worldAt(ivec2 pixel) {
    vec2 uv = (vec2(pixel) + 0.5) / vec2(textureSize(DepthSampler, 0));
    vec4 p = ToWorld * vec4(vec3(uv, texelFetch(DepthSampler, pixel, 0).r) * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

float bend(ivec2 here, ivec2 offset) {
    ivec2 end = here + 2 * offset;
    // Nothing to read beyond the border of the screen, the other side must do.
    if (any(lessThan(end, ivec2(0))) || any(greaterThanEqual(end, textureSize(DepthSampler, 0)))) return 1e9;
    return abs(texelFetch(DepthSampler, here, 0).r - 2.0 * texelFetch(DepthSampler, here + offset, 0).r
            + texelFetch(DepthSampler, end, 0).r);
}

// One screen pixel along the face. Same rule as in pixel_light.fsh: the straighter side stays on the same face.
vec3 slope(ivec2 here, vec3 center, ivec2 offset) {
    if (bend(here, offset) < bend(here, -offset)) return worldAt(here + offset) - center;
    return center - worldAt(here - offset);
}

bool isFlat(vec3 normal) {
    return max(abs(normal.x), max(abs(normal.y), abs(normal.z))) > 0.985;
}

// Same numbers as in pixel_light.fsh.
int faceId(vec3 normal) {
    return isFlat(normal) ? int(dot(abs(normal), vec3(1.0, 3.0, 5.0)) + max(normal.x + normal.y + normal.z, 0.0) + 0.5) : 0;
}

vec3 faceNormal(int face) {
    vec3 normal = vec3(0.0);
    normal[(face - 1) / 2] = (face & 1) == 0 ? 1.0 : -1.0;
    return normal;
}

// How badly the light of another place fits here, 0 = same light pixel.
// Two faces can meet inside one light pixel, but their light has nothing in common. A place in the inner corner
// lies on both faces, so the position alone cannot tell them apart: the light brings along the face it was made for.
float mismatch(vec3 there, float sampleFace, vec3 own, vec3 normal, int ownFace, float offFace) {
    int face = int(sampleFace * 255.0 + 0.5);
    float cost = face == ownFace ? 0.0 : WRONG_SIDE;
    // That face is certain, the own one is only a guess where it is one screen pixel wide.
    if (face >= 1 && face <= 6) normal = faceNormal(face);
    if (abs(dot(there - own, normal)) > offFace) cost += OTHER_FACE;
    // Off the face by the same step as in pixel_light.fsh, so both agree where a light pixel ends.
    vec3 toSurface = CameraOffset + normal * 0.02;
    vec3 away = floor(onTexture(there + toSurface) * PIXELS) - floor(onTexture(own + toSurface) * PIXELS);
    return cost + min(dot(away, away), 1e3);
}

// Light was calculated for every second or fourth pixel. Of the 4 around this one, take the one on the same face
// and light pixel: edges stay as sharp as at full size. Blending would blur them.
vec3 pixelLight() {
    ivec2 here = ivec2(gl_FragCoord.xy);
    if (texelFetch(DepthSampler, here, 0).r >= 1.0) return vec3(1.0);
    int scale = int(LightScale);
    ivec2 base = here / scale;
    ivec2 rest = here % scale;
    ivec2 closest = rest * 2 / scale; // tried first, it is usually the right one
    ivec2 last = textureSize(LightSampler, 0) - 1;
    ivec2 near[4];
    vec4 lights[4];
    for (int i = 0; i < 4; i++) {
        near[i] = min(base + sign(rest) * abs(closest - ivec2(i & 1, i >> 1)), last);
        lights[i] = texelFetch(LightSampler, near[i], 0);
    }
    // Most of the screen: without a difference there is nothing to choose, and no position to calculate.
    if (lights[0].rgb == lights[1].rgb && lights[0].rgb == lights[2].rgb && lights[0].rgb == lights[3].rgb)
        return lights[0].rgb * MAX_LIGHT;

    vec3 own = worldAt(here);
    vec3 across = slope(here, own, ivec2(1, 0));
    vec3 up = slope(here, own, ivec2(0, 1));
    vec3 normal = normalize(cross(across, up));
    if (dot(normal, own) > 0.0) normal = -normal;
    if (isFlat(normal)) normal = round(normal);
    int face = faceId(normal);
    float offFace = OFF_FACE * min(length(across), length(up));
    float best = 1e9;
    vec3 light = lights[0].rgb;
    for (int i = 0; i < 4 && best >= 0.5; i++) {
        float cost = mismatch(worldAt(near[i] * scale), lights[i].a, own, normal, face, offFace);
        if (cost < best) {
            best = cost;
            light = lights[i].rgb;
        }
    }
    // The tip of a corner or of a light pixel: none of the 4 fits, so look one step further.
    for (int i = 0; i < 16 && best >= 0.5; i++) {
        ivec2 far = clamp(base + ivec2(i & 3, i >> 2) - 1, ivec2(0), last);
        vec4 found = texelFetch(LightSampler, far, 0);
        float cost = mismatch(worldAt(far * scale), found.a, own, normal, face, offFace);
        if (cost < best) {
            best = cost;
            light = found.rgb;
        }
    }
    return light * MAX_LIGHT;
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
