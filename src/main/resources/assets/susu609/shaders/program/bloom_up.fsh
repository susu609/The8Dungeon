#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D DetailSampler;

in vec2 texCoord;
in vec2 oneTexel;

out vec4 fragColor;

// Part of the wide blur in each step; the rest is the sharper glow close to the light.
const float WIDE = 0.85;

// Dual filter blur, upsample step: 8 reads per pixel, plus 1 for the sharper level.
void main() {
    vec2 h = oneTexel * 0.5;
    vec3 sum = texture(DiffuseSampler, texCoord + vec2(-h.x * 2.0, 0.0)).rgb;
    sum += texture(DiffuseSampler, texCoord + vec2(h.x * 2.0, 0.0)).rgb;
    sum += texture(DiffuseSampler, texCoord + vec2(0.0, -h.y * 2.0)).rgb;
    sum += texture(DiffuseSampler, texCoord + vec2(0.0, h.y * 2.0)).rgb;
    sum += texture(DiffuseSampler, texCoord + vec2(-h.x, -h.y)).rgb * 2.0;
    sum += texture(DiffuseSampler, texCoord + vec2(h.x, -h.y)).rgb * 2.0;
    sum += texture(DiffuseSampler, texCoord + vec2(-h.x, h.y)).rgb * 2.0;
    sum += texture(DiffuseSampler, texCoord + vec2(h.x, h.y)).rgb * 2.0;
    fragColor = vec4(mix(texture(DetailSampler, texCoord).rgb, sum / 12.0, WIDE), 1.0);
}
