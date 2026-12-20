#version 150

uniform sampler2D HalfSampler;
uniform sampler2D QuarterSampler;
uniform sampler2D EighthSampler;
uniform sampler2D SixteenthSampler;
uniform sampler2D ThirtysecondSampler;
uniform sampler2D SixtyfourthSampler;
uniform sampler2D DepthSampler;

uniform vec2 HalfSize;
uniform vec2 QuarterSize;
uniform vec2 EighthSize;
uniform vec2 SixteenthSize;
uniform vec2 ThirtysecondSize;
uniform vec2 SixtyfourthSize;

uniform float Strength;
uniform float Weight0;
uniform float Weight1;
uniform float Weight2;
uniform float Weight3;
uniform float Weight4;
uniform float Weight5;
uniform float MaxDistance;
uniform float NearPlane;
uniform float FarPlane;
uniform float DistanceFadeRange;

in vec2 texCoord;

out vec4 fragColor;

float linearize_depth(float depth) {
    float zNdc = depth * 2.0 - 1.0;
    float denominator = FarPlane + NearPlane - zNdc * (FarPlane - NearPlane);
    return (2.0 * NearPlane * FarPlane) / max(denominator, 1.0e-6);
}

vec3 centered_sample(sampler2D sampler, vec2 uv, vec2 levelSize) {
    vec2 halfTexelX = vec2(0.5 / max(levelSize.x, 1.0), 0.0);
    return (texture(sampler, uv - halfTexelX).rgb + texture(sampler, uv + halfTexelX).rgb) * 0.5;
}

// Drawn with additive blending (dst + src, destination alpha kept), so only the bloom contribution is output.
void main() {
    vec2 uv = texCoord;
    float depth = texture(DepthSampler, uv).r;
    if (depth >= 0.9999) {
        fragColor = vec4(0.0);
        return;
    }

    float sceneDistance = linearize_depth(depth);
    float distanceMask = 1.0 - smoothstep(MaxDistance, MaxDistance + DistanceFadeRange, sceneDistance);
    vec3 bloomColor = centered_sample(HalfSampler, uv, HalfSize) * Weight0;
    bloomColor += centered_sample(QuarterSampler, uv, QuarterSize) * Weight1;
    bloomColor += centered_sample(EighthSampler, uv, EighthSize) * Weight2;
    bloomColor += centered_sample(SixteenthSampler, uv, SixteenthSize) * Weight3;
    bloomColor += centered_sample(ThirtysecondSampler, uv, ThirtysecondSize) * Weight4;
    bloomColor += centered_sample(SixtyfourthSampler, uv, SixtyfourthSize) * Weight5;
    bloomColor *= Strength * distanceMask;
    fragColor = vec4(bloomColor, 0.0);
}
