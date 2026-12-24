#version 330 compatibility

uniform sampler2D colortex0;
uniform vec3 sunPosition;
uniform mat4 gbufferProjection;
uniform float aspectRatio;

in vec2 texcoord;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 fragColor;

float luminance(vec3 color) {
    return dot(color, vec3(0.2126, 0.7152, 0.0722));
}

void main() {
    vec4 source = texture(colortex0, texcoord);
    vec3 scene = max(source.rgb, vec3(0.0));

    // Gentle contrast and colour grading, without relying on uninitialised buffers.
    vec3 graded = scene / (scene + vec3(0.28));
    graded = pow(max(graded, vec3(0.0)), vec3(0.94));
    graded = mix(graded, vec3(luminance(graded)), 0.025);

    // A restrained radial light-shaft approximation centred on Iris' sun position.
    vec4 sunClip = gbufferProjection * vec4(sunPosition, 1.0);
    float safeW = max(abs(sunClip.w), 0.0001);
    vec2 sunUv = sunClip.xy / safeW * 0.5 + 0.5;
    float sunOnScreen = step(0.0, sunClip.w)
        * (1.0 - smoothstep(0.45, 0.85, length((sunUv - 0.5) * vec2(aspectRatio, 1.0))));

    vec2 rayStep = (texcoord - sunUv) * 0.022;
    float rayEnergy = 0.0;
    for (int i = 0; i < 20; i++) {
        float weight = 1.0 - float(i) / 20.0;
        vec2 sampleUv = clamp(texcoord - rayStep * float(i), vec2(0.0), vec2(1.0));
        rayEnergy += luminance(texture(colortex0, sampleUv).rgb) * weight;
    }
    rayEnergy = max(rayEnergy / 210.0 - luminance(scene) * 0.06, 0.0);
    graded += vec3(1.0, 0.82, 0.58) * rayEnergy * 0.075 * sunOnScreen;

    // Subtle edge shading.
    float edge = length((texcoord - 0.5) * vec2(aspectRatio, 1.0));
    float vignette = 1.0 - smoothstep(0.48, 0.9, edge) * 0.12;
    vec3 finalColor = clamp(graded * vignette, 0.0, 1.0);

    fragColor = vec4(finalColor, source.a);
}
