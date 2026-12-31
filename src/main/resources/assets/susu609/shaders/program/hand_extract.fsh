#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler; // only the hands: 0..1/3 = main hand, ..2/3 = offhand, ..1 = gives no light
// For each hand: color and strength of its light (a = 0 for none), the glowing box of the item model,
// and the way from the screen to that model.
uniform vec4 MainGlow;
uniform vec3 MainMin;
uniform vec3 MainMax;
uniform mat4 MainToItem;
uniform vec4 OffGlow;
uniform vec3 OffMin;
uniform vec3 OffMax;
uniform mat4 OffToItem;

in vec2 texCoord;
in vec2 oneTexel;

out vec4 fragColor;

// The game shades the sides of an item like those of a stone. What gives light has no dark side: up to this much back.
const float UNSHADE = 1.7;
const float SLACK = 0.004;

// Light of this pixel when it belongs to a glowing part, a = 0 when not.
vec4 glowAt(vec2 uv) {
    float depth = texture(DepthSampler, uv).r * 3.0;
    if (depth > 2.0) return vec4(0.0);
    bool main = depth < 1.0;
    vec4 p = (main ? MainToItem : OffToItem) * vec4(vec3(uv, fract(depth)) * 2.0 - 1.0, 1.0);
    vec3 place = p.xyz / p.w;
    bool inside = all(greaterThan(place, (main ? MainMin : OffMin) - SLACK))
               && all(lessThan(place, (main ? MainMax : OffMax) + SLACK));
    return inside ? (main ? MainGlow : OffGlow) : vec4(0.0);
}

// Dark pixels, like the frame of a lantern, stay dark.
vec3 unshaded(vec3 color, vec4 glow) {
    float high = max(color.r, max(color.g, color.b));
    if (glow.a <= 0.0) return color;
    return color * mix(1.0, clamp(1.0 / max(high, 1e-3), 1.0, UNSHADE), smoothstep(0.25, 0.5, high));
}

vec3 bright(vec2 uv) {
    vec4 glow = glowAt(uv);
    vec3 color = unshaded(texture(DiffuseSampler, uv).rgb, glow);
    return color * glow.rgb * glow.a * smoothstep(0.3, 0.9, max(color.r, max(color.g, color.b)));
}

void main() {
    vec2 h = oneTexel * 0.5;
    vec3 sum = bright(texCoord + vec2(-h.x, -h.y)) + bright(texCoord + vec2(h.x, -h.y))
             + bright(texCoord + vec2(-h.x, h.y)) + bright(texCoord + vec2(h.x, h.y));
    fragColor = vec4(sum * 0.25, 1.0);
}
