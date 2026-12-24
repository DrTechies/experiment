#version 330 compatibility

uniform sampler2D colortex0;
uniform vec3 sunPosition;
uniform mat4 gbufferProjection;
uniform float aspectRatio;
uniform vec2 viewSize;

in vec2 texcoord;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 fragColor;

float luminance(vec3 color) {
    return dot(color, vec3(0.2126, 0.7152, 0.0722));
}

void main() {
    vec2 px = 1.0 / max(viewSize, vec2(1.0));
    vec3 center = texture(colortex0, texcoord).rgb;
    vec3 north = texture(colortex0, texcoord + vec2(0.0, px.y)).rgb;
    vec3 south = texture(colortex0, texcoord - vec2(0.0, px.y)).rgb;
    vec3 east  = texture(colortex0, texcoord + vec2(px.x, 0.0)).rgb;
    vec3 west  = texture(colortex0, texcoord - vec2(px.x, 0.0)).rgb;

    // Mild edge smoothing: keep detail, soften only sharp neighbouring luminance changes.
    float lumaCenter = luminance(center);
    float lumaMin = min(lumaCenter, min(min(luminance(north), luminance(south)),
                                        min(luminance(east), luminance(west))));
    float lumaMax = max(lumaCenter, max(max(luminance(north), luminance(south)),
                                        max(luminance(east), luminance(west))));
    float edge = smoothstep(0.055, 0.20, lumaMax - lumaMin);
    vec3 neighbourAverage = (north + south + east + west) * 0.25;
    vec3 scene = mix(center, neighbourAverage, edge * 0.18);

    // Lower exposure, lifted shadow detail, and a restrained cinematic contrast curve.
    vec3 exposed = max(scene, vec3(0.0)) * 0.78;
    vec3 graded = exposed / (exposed + vec3(0.48));
    graded = pow(max(graded, vec3(0.0)), vec3(1.10));
    graded = mix(vec3(luminance(graded)), graded, 1.08);

    // Softer, dimmer screen-space sunlight; it should read as atmosphere, not a white wash.
    vec4 sunClip = gbufferProjection * vec4(sunPosition, 1.0);
    float safeW = max(abs(sunClip.w), 0.0001);
    vec2 sunUv = sunClip.xy / safeW * 0.5 + 0.5;
    float sunOnScreen = step(0.0, sunClip.w)
        * (1.0 - smoothstep(0.40, 0.82,
            length((sunUv - 0.5) * vec2(aspectRatio, 1.0))));

    vec2 rayStep = (texcoord - sunUv) * 0.018;
    float rayEnergy = 0.0;
    for (int i = 0; i < 16; i++) {
        float weight = 1.0 - float(i) / 16.0;
        vec2 sampleUv = clamp(texcoord - rayStep * float(i), vec2(0.0), vec2(1.0));
        rayEnergy += luminance(texture(colortex0, sampleUv).rgb) * weight;
    }
    rayEnergy = max(rayEnergy / 136.0 - luminance(scene) * 0.075, 0.0);
    graded += vec3(1.0, 0.82, 0.62) * rayEnergy * 0.022 * sunOnScreen;

    float cornerDistance = length((texcoord - 0.5) * vec2(aspectRatio, 1.0));
    float vignette = 1.0 - smoothstep(0.44, 0.88, cornerDistance) * 0.20;
    fragColor = vec4(clamp(graded * vignette, 0.0, 1.0), 1.0);
}
