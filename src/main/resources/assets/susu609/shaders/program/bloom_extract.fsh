#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler;
uniform sampler2D BlockSampler; // see pixel_light.fsh
uniform float HasBlocks;
uniform mat4 ToWorld;
uniform vec3 CameraOffset;
uniform vec3 GridOrigin;
// Glowing parts of dropped items: box and color, a = strength.
uniform float ItemCount;
uniform vec3 ItemMin0;
uniform vec3 ItemMax0;
uniform vec4 ItemGlow0;
uniform vec3 ItemMin1;
uniform vec3 ItemMax1;
uniform vec4 ItemGlow1;
uniform vec3 ItemMin2;
uniform vec3 ItemMax2;
uniform vec4 ItemGlow2;
uniform vec3 ItemMin3;
uniform vec3 ItemMax3;
uniform vec4 ItemGlow3;

in vec2 texCoord;
in vec2 oneTexel;

out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

const ivec3 GRID = ivec3(32, 16, 32);
const float MAX_STRENGTH = 2.0;
const float SLACK = 0.02;

bool inside(vec3 p, vec3 low, vec3 high) {
    return all(greaterThan(p, low - SLACK)) && all(lessThan(p, high + SLACK));
}

// Color and strength of the registered glow at this place, a = 0 where nothing glows.
vec4 glowAt(vec2 uv, float depth) {
    vec4 p = ToWorld * vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
    vec3 view = p.xyz / p.w;
    // A little further, or the face of a full block would belong to the air in front of it.
    vec3 place = view + normalize(view) * SLACK + CameraOffset;
    int items = int(ItemCount + 0.5);
    if (items > 0 && inside(place, ItemMin0, ItemMax0)) return ItemGlow0;
    if (items > 1 && inside(place, ItemMin1, ItemMax1)) return ItemGlow1;
    if (items > 2 && inside(place, ItemMin2, ItemMax2)) return ItemGlow2;
    if (items > 3 && inside(place, ItemMin3, ItemMax3)) return ItemGlow3;

    place -= GridOrigin;
    ivec3 cell = ivec3(floor(place));
    if (HasBlocks < 0.5 || any(lessThan(cell, ivec3(0))) || any(greaterThanEqual(cell, GRID))) return vec4(0.0);
    ivec2 at = ivec2(cell.x + cell.z * GRID.x, cell.y + GRID.y);
    vec4 box = texelFetch(BlockSampler, at, 0);
    if (box.a < 0.99) return vec4(0.0);
    ivec3 steps = ivec3(box.rgb * 255.0 + 0.5);
    if (!inside(fract(place), vec3(steps & 15) / 16.0, vec3((steps >> 4) + 1) / 16.0)) return vec4(0.0);
    vec4 glow = texelFetch(BlockSampler, at + ivec2(0, GRID.y), 0);
    return vec4(glow.rgb, glow.a * MAX_STRENGTH);
}

// Only what is really bright glows. The sky (depth 1) never does, or every day scene would wash out.
vec3 bright(vec2 uv) {
    float depth = texture(DepthSampler, uv).r;
    if (depth >= 1.0) return vec3(0.0);
    vec3 color = texture(DiffuseSampler, uv).rgb;
    // Lava and flames have a low luminance, their mark is much more red than blue.
    float fire = smoothstep(0.38, 0.65, color.r - color.b) * color.r;
    float white = smoothstep(0.75, 1.0, dot(color, LUMA)) * 0.7;
    // Dark pixels in a glow box, like the logs of a campfire, stay dark.
    vec4 glow = glowAt(uv, depth);
    float part = smoothstep(0.3, 0.9, max(color.r, max(color.g, color.b))) * glow.a;
    return max(color * max(fire, white), color * glow.rgb * part);
}

void main() {
    vec2 h = oneTexel * 0.5;
    vec3 sum = bright(texCoord + vec2(-h.x, -h.y)) + bright(texCoord + vec2(h.x, -h.y))
             + bright(texCoord + vec2(-h.x, h.y)) + bright(texCoord + vec2(h.x, h.y));
    fragColor = vec4(sum * 0.25, 1.0);
}
