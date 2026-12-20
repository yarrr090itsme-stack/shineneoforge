#version 330

#moj_import <fog.glsl>

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float AlphaCutout;

in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
in float bloomStrength;

layout(location = 0) out vec4 fragColor;
layout(location = 1) out vec4 bloomColor;

float shine_fog_value(float distance, float fogStart, float fogEnd) {
    if (distance <= fogStart) {
        return 0.0;
    }
    if (distance >= fogEnd) {
        return 1.0;
    }
    return smoothstep(fogStart, fogEnd, distance);
}

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    if (color.a < AlphaCutout) {
        discard;
    }

    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
    if (bloomStrength <= 1.0e-5) {
        bloomColor = vec4(0.0);
    } else {
        float fogAttenuation = 1.0 - shine_fog_value(vertexDistance, FogStart, FogEnd);
        bloomColor = vec4(fragColor.rgb * fragColor.a * fogAttenuation, clamp(bloomStrength / 5.0, 0.0, 1.0));
    }
}
