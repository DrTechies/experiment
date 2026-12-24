#version 330 compatibility

uniform sampler2D colortex0;
uniform sampler2D colortex1;
uniform sampler2D depthtex0;
uniform vec2 viewSize;
uniform vec3 sunPosition;
uniform mat4 gbufferProjection;

/* DRAWBUFFERS:01 */

void main() {
    vec2 uv = gl_TexCoord[0].st;
    vec3 scene = texture(colortex0, uv).rgb;
    vec3 history = texture(colortex1, uv).rgb;

    // Soft cinematic contrast and restrained colour grading.
    vec3 graded = scene / (scene + vec3(0.32));
    graded = pow(max(graded, vec3(0.0)), vec3(0.92));
    graded = mix(graded, vec3(dot(graded, vec3(0.2126, 0.7152, 0.0722))), 0.035);

    // Screen-space sun streaks, kept subtle to avoid washing out the scene.
    vec4 sunClip = gbufferProjection * vec4(sunPosition, 1.0);
    vec2 sunUv = sunClip.xy / max(abs(sunClip.w), 0.001) * 0.5 + 0.5;
    vec2 rayStep = (uv - sunUv) * 0.018;
    float rayEnergy = 0.0;
    for (int i = 0; i < 20; i++) {
        vec2 sampleUv = clamp(uv - rayStep * (float(i) / 19.0), vec2(0.0), vec2(1.0));
        vec3 sampleColour = texture(colortex0, sampleUv).rgb;
        rayEnergy += dot(sampleColour, vec3(0.2126, 0.7152, 0.0722));
    }
    rayEnergy = clamp((rayEnergy / 20.0 - dot(scene, vec3(0.2126, 0.7152, 0.0722))) * 0.08, 0.0, 0.035);
    graded += vec3(1.0, 0.78, 0.48) * rayEnergy;

    // Persistent-frame blend supplies a restrained motion-trail effect.
    vec3 withBlur = mix(graded, history, 0.055);
    float edge = length((uv - 0.5) * vec2(1.0, viewSize.y / max(viewSize.x, 1.0)));
    float vignette = 1.0 - smoothstep(0.42, 0.82, edge);
    vec3 finalColour = withBlur * mix(0.88, 1.0, vignette);

    gl_FragData[0] = vec4(finalColour, 1.0);
    gl_FragData[1] = vec4(scene, 1.0);
}
