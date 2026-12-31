#version 150

uniform sampler2D DepthSampler;
// Shapes of the blocks around the camera, one row of 32x32 columns per height.
// A light has no shadow box, its 2nd and 3rd layer belong to bloom_extract.fsh.
// A block has up to 3 boxes, each 16 rows lower: rgb = first and last 1/16 step on x, y and z, a = number of boxes.
// Below them 2 more layers: one channel per light, how many blocks its light walks to get here (+1, 0 = never).
uniform sampler2D BlockSampler;
uniform mat4 ToWorld;
uniform vec3 CameraOffset;
uniform vec3 GridOrigin;
uniform float Strength;
uniform float LightScale; // screen pixels per pixel of this target
// xyz = position, w = light level (0 = unused). All positions are relative to the camera's block.
uniform vec4 Light0;
uniform vec4 Light1;
uniform vec4 Light2;
uniform vec4 Light3;
uniform vec4 Light4;
uniform vec4 Light5;
uniform vec4 Light6;
uniform vec4 Light7;
uniform vec3 LightColor0;
uniform vec3 LightColor1;
uniform vec3 LightColor2;
uniform vec3 LightColor3;
uniform vec3 LightColor4;
uniform vec3 LightColor5;
uniform vec3 LightColor6;
uniform vec3 LightColor7;
// 0..1, lights fade in and out.
uniform vec4 FadesA;
uniform vec4 FadesB;
// 0..1, how much of its light a block or mob can hold back. 0 costs no ray.
uniform vec4 ShadowsA;
uniform vec4 ShadowsB;
// Bit i of a mask: box i can shade that light.
uniform vec4 BoxMasksA;
uniform vec4 BoxMasksB;
uniform vec3 BoxMin0;
uniform vec3 BoxMax0;
uniform vec3 BoxMin1;
uniform vec3 BoxMax1;
uniform vec3 BoxMin2;
uniform vec3 BoxMax2;
uniform vec3 BoxMin3;
uniform vec3 BoxMax3;
uniform vec3 BoxMin4;
uniform vec3 BoxMax4;
uniform vec3 BoxMin5;
uniform vec3 BoxMax5;
uniform vec3 BoxMin6;
uniform vec3 BoxMax6;
uniform vec3 BoxMin7;
uniform vec3 BoxMax7;

in vec2 oneTexel;

out vec4 fragColor;

const ivec3 GRID = ivec3(32, 16, 32);
const float PIXELS = 8.0; // light pixels per block, each covers 2x2 pixels of a block texture
const float LEVELS = 7.0;  // brightness steps, fewer = more retro
const int MAX_STEPS = 32;
const float SHADOW = 0.6;
const float GLOW = 0.55;
const float COLOR = 0.45;  // how much of its color a light gives to the blocks
const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);
const int PATH_LAYER = 3;
const float FAINT = 0.04;  // weaker light is not worth a ray
// A light this much weaker than the strongest one here needs no ray, its shadow could hardly be seen.
// Shadows fade in up to twice that, or they would end in a hard line.
const float WEAK = 0.15;
const float MAX_LIGHT = 2.4; // the target stores 0..1, visual_composite.fsh multiplies this back

// The game stretches block textures by 4 pixels of the texture atlas (1024 wide), to hide seams. The light pixels
// follow, or they would end one screen pixel beside the texture pixels when seen from near.
const float STRETCH = 4.0 / 1024.0;

vec3 onTexture(vec3 p) {
    return p + (0.5 - fract(p)) * STRETCH;
}

vec3 worldAt(vec2 uv) {
    vec4 p = ToWorld * vec4(vec3(uv, texture(DepthSampler, uv).r) * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

// How far the next two pixels are from a straight line. Depth is linear on screen along a flat face.
float bend(float depth, vec2 uv, vec2 offset) {
    vec2 end = uv + 2.0 * offset;
    // Nothing to read beyond the border of the screen, the other side must do.
    if (min(end.x, end.y) < 0.0 || max(end.x, end.y) > 1.0) return 1e9;
    return abs(depth - 2.0 * texture(DepthSampler, uv + offset).r + texture(DepthSampler, end).r);
}

// The straighter side stays on the same face, so edges and corners get no outline.
vec3 slope(float depth, vec3 center, vec2 uv, vec2 offset) {
    if (bend(depth, uv, offset) < bend(depth, uv, -offset)) return worldAt(uv + offset) - center;
    return center - worldAt(uv - offset);
}

bool inside(vec3 p, vec3 low, vec3 high) {
    return all(greaterThan(p, low)) && all(lessThan(p, high));
}

bool blockedByBox(vec3 from, vec3 inverse, vec3 low, vec3 high) {
    vec3 a = (low - from) * inverse;
    vec3 b = (high - from) * inverse;
    vec3 near = min(a, b);
    vec3 far = max(a, b);
    float enter = max(near.x, max(near.y, near.z));
    float leave = min(far.x, min(far.y, far.z));
    return enter < leave && leave > 0.0 && enter < 1.0;
}

bool blockedInCell(ivec3 cell, vec3 from, vec3 inverse) {
    if (any(lessThan(cell, ivec3(0))) || any(greaterThanEqual(cell, GRID))) return false;
    int count = 1;
    for (int i = 0; i < count; i++) {
        vec4 shape = texelFetch(BlockSampler, ivec2(cell.x + cell.z * GRID.x, cell.y + i * GRID.y), 0);
        if (i == 0) count = int(shape.a * 255.0 + 0.5);
        if (count == 0) return false;
        ivec3 steps = ivec3(shape.rgb * 255.0 + 0.5);
        vec3 low = vec3(cell) + vec3(steps & 15) / 16.0;
        vec3 high = vec3(cell) + vec3((steps >> 4) + 1) / 16.0;
        if (!inside(from, low, high) && blockedByBox(from, inverse, low, high)) return true;
    }
    return false;
}

// Walks block by block from the surface to the light.
bool blockedByBlock(vec3 from, vec3 to) {
    vec3 ray = to - from + vec3(1e-5);
    ivec3 cell = ivec3(floor(from));
    ivec3 last = ivec3(floor(to));
    ivec3 stride = ivec3(sign(ray));
    vec3 inverse = 1.0 / ray;
    vec3 perBlock = abs(inverse);
    vec3 next = mix(from - floor(from), floor(from) + 1.0 - from, greaterThan(ray, vec3(0.0))) * perBlock;
    // A thin block also shades the floor in its own cell.
    if (blockedInCell(cell, from, inverse)) return true;
    for (int i = 0; i < MAX_STEPS; i++) {
        if (min(next.x, min(next.y, next.z)) >= 1.0) return false;
        if (next.x < next.y && next.x < next.z) { cell.x += stride.x; next.x += perBlock.x; }
        else if (next.y < next.z) { cell.y += stride.y; next.y += perBlock.y; }
        else { cell.z += stride.z; next.z += perBlock.z; }
        if (cell == last) return false;
        if (blockedInCell(cell, from, inverse)) return true;
    }
    return false;
}

// How much of this light the game itself brings to this place, 1 = directly, 0 = not at all.
// Only light that is here can be taken away by a shadow: a torch behind a wall must not darken this side.
float presence(ivec3 cell, ivec3 lightCell, float path) {
    if (any(lessThan(cell, ivec3(0))) || any(greaterThanEqual(cell, GRID))) return 1.0;
    if (path < 0.5) return 0.0;
    ivec3 straight = abs(lightCell - cell);
    float detour = path - 1.0 - float(straight.x + straight.y + straight.z);
    return clamp(1.0 - (detour - 4.0) / 8.0, 0.0, 1.0);
}

// Goes to the alpha channel, visual_composite.fsh compares it: 1..6 = the side a face looks to, 0 = no flat face.
float faceId(vec3 normal, bool flatFace) {
    return flatFace ? (dot(abs(normal), vec3(1.0, 3.0, 5.0)) + max(normal.x + normal.y + normal.z, 0.0)) / 255.0 : 0.0;
}

void main() {
    // This target is smaller than the screen: each pixel answers for one exact screen pixel.
    vec2 uv = (floor(gl_FragCoord.xy) * LightScale + 0.5) * oneTexel;
    fragColor = vec4(1.0 / MAX_LIGHT);
    float depth = texture(DepthSampler, uv).r;
    if (Strength <= 0.0 || depth >= 1.0) return;

    vec3 view = worldAt(uv);
    vec3 normal = normalize(cross(slope(depth, view, uv, vec2(oneTexel.x, 0.0)), slope(depth, view, uv, vec2(0.0, oneTexel.y))));
    if (dot(normal, view) > 0.0) normal = -normal;
    vec3 size = abs(normal);
    bool flatFace = max(size.x, max(size.y, size.z)) > 0.985;
    if (flatFace) normal = round(normal);

    // One light value for each 1/8 block: this is what makes the light look like pixels.
    vec3 surface = view + CameraOffset + normal * 0.02;
    vec3 pixel = (floor(onTexture(surface) * PIXELS) + 0.5) / PIXELS;
    // Rounded only along the face: rounding across it could move the point into a block or a mob.
    if (flatFace) pixel = mix(pixel, surface, abs(normal));
    vec4 lights[8] = vec4[8](Light0, Light1, Light2, Light3, Light4, Light5, Light6, Light7);
    vec3 colors[8] = vec3[8](LightColor0, LightColor1, LightColor2, LightColor3,
                             LightColor4, LightColor5, LightColor6, LightColor7);
    vec3 lows[8] = vec3[8](BoxMin0, BoxMin1, BoxMin2, BoxMin3, BoxMin4, BoxMin5, BoxMin6, BoxMin7);
    vec3 highs[8] = vec3[8](BoxMax0, BoxMax1, BoxMax2, BoxMax3, BoxMax4, BoxMax5, BoxMax6, BoxMax7);
    float masks[8] = float[8](BoxMasksA.x, BoxMasksA.y, BoxMasksA.z, BoxMasksA.w,
                              BoxMasksB.x, BoxMasksB.y, BoxMasksB.z, BoxMasksB.w);
    float fades[8] = float[8](FadesA.x, FadesA.y, FadesA.z, FadesA.w, FadesB.x, FadesB.y, FadesB.z, FadesB.w);
    float shadows[8] = float[8](ShadowsA.x, ShadowsA.y, ShadowsA.z, ShadowsA.w,
                                ShadowsB.x, ShadowsB.y, ShadowsB.z, ShadowsB.w);
    ivec3 cell = ivec3(floor(pixel - GridOrigin));
    vec4 pathsA = texelFetch(BlockSampler, ivec2(cell.x + cell.z * GRID.x, cell.y + PATH_LAYER * GRID.y), 0) * 255.0;
    vec4 pathsB = texelFetch(BlockSampler, ivec2(cell.x + cell.z * GRID.x, cell.y + (PATH_LAYER + 1) * GRID.y), 0) * 255.0;
    float paths[8] = float[8](pathsA.x, pathsA.y, pathsA.z, pathsA.w, pathsB.x, pathsB.y, pathsB.z, pathsB.w);
    // The floor next to the feet of a mob is in its shadow, the mob itself is not.
    float feet = flatFace && normal.y > 0.5 ? 0.05 : -0.25;
    float reach = 0.0;
    vec3 mixed = vec3(0.0); // lit, by color
    float lit = 0.0;  // light that arrives
    float soft = 0.0; // light around the corner, on faces turned away
    float powers[8]; // how strong each light is at this place without shadows
    float strongest = 0.0;
    for (int i = 0; i < 8; i++) {
        powers[i] = 0.0;
        float near = 1.0 - length(lights[i].xyz - pixel) / max(lights[i].w, 1e-3);
        if (near <= 0.0 || near * near < FAINT) continue;
        powers[i] = near * near * fades[i] * presence(cell, ivec3(floor(lights[i].xyz - GridOrigin)), paths[i]);
        strongest = max(strongest, powers[i]);
    }
    for (int i = 0; i < 8; i++) {
        float power = powers[i];
        if (power <= 0.0) continue;
        vec3 ray = lights[i].xyz - pixel;
        reach += power;
        float facing = dot(normal, normalize(ray));
        // Plants and mobs have no clean face, they take light from both sides.
        if (!flatFace) facing = abs(facing);
        if (facing <= 0.0) {
            // Goes on from the 0.4 below, so a round or stepped shape has no hard line.
            soft += power * (0.4 + 0.2 * facing);
            continue;
        }

        float shadow = shadows[i] * smoothstep(WEAK, 2.0 * WEAK, power / strongest);
        bool shaded = false;
        vec3 inverse = 1.0 / (ray + vec3(1e-5));
        int mask = shadow > 0.0 ? int(masks[i]) : 0;
        for (int j = 0; mask != 0 && !shaded; j++, mask >>= 1) {
            shaded = (mask & 1) != 0 && blockedByBox(pixel, inverse, lows[j], highs[j])
                    && !inside(pixel, lows[j] + vec3(-0.25, feet, -0.25), highs[j] + 0.25);
        }
        shaded = shaded || (shadow > 0.0 && blockedByBlock(pixel - GridOrigin, lights[i].xyz - GridOrigin));
        if (shaded) power *= 1.0 - shadow;
        float arrives = power * (0.4 + 0.6 * facing);
        lit += arrives;
        mixed += arrives * colors[i];
    }
    float shade = reach > 0.0 ? (1.0 - min((lit + soft) / (reach * 0.6), 1.0)) * reach / (reach + 0.08) : 0.0;
    float light = (1.0 - SHADOW * shade) * (1.0 + GLOW * min(lit, 1.0));
    light = floor(light * LEVELS + 0.5) / LEVELS;
    // A color only shifts the light, it does not make it darker.
    vec3 hue = lit > 0.0 ? mixed / max(dot(mixed, LUMA), 1e-4) : vec3(1.0);
    float tint = COLOR * floor(min(lit * 2.0, 1.0) * LEVELS + 0.5) / LEVELS;
    fragColor = vec4(mix(vec3(1.0), light * mix(vec3(1.0), hue, tint), Strength) / MAX_LIGHT, faceId(normal, flatFace));
}
