#version 150

uniform sampler2D DiffuseSampler;

in vec2 texCoord;
in vec2 oneTexel;

out vec4 fragColor;

// Dual filter blur, downsample step: 5 reads per pixel.
void main() {
    vec3 sum = texture(DiffuseSampler, texCoord).rgb * 4.0;
    sum += texture(DiffuseSampler, texCoord + oneTexel * vec2(-1.0, -1.0)).rgb;
    sum += texture(DiffuseSampler, texCoord + oneTexel * vec2(1.0, -1.0)).rgb;
    sum += texture(DiffuseSampler, texCoord + oneTexel * vec2(-1.0, 1.0)).rgb;
    sum += texture(DiffuseSampler, texCoord + oneTexel * vec2(1.0, 1.0)).rgb;
    fragColor = vec4(sum / 8.0, 1.0);
}
