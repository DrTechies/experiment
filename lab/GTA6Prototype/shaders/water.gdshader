shader_type spatial;
render_mode blend_mix, depth_draw_opaque, cull_back;

uniform vec4 deep_color : source_color = vec4(0.015, 0.13, 0.19, 1.0);
uniform vec4 shallow_color : source_color = vec4(0.08, 0.34, 0.39, 1.0);

void fragment() {
	float wave_a = sin(UV.x * 48.0 + TIME * 0.55 + sin(UV.y * 22.0)) * 0.5 + 0.5;
	float wave_b = cos(UV.y * 63.0 - TIME * 0.38 + UV.x * 8.0) * 0.5 + 0.5;
	float ripple = smoothstep(0.35, 0.92, wave_a * 0.55 + wave_b * 0.45);
	ALBEDO = mix(deep_color.rgb, shallow_color.rgb, ripple * 0.42);
	METALLIC = 0.38;
	ROUGHNESS = 0.19 + ripple * 0.08;
	SPECULAR = 0.82;
}
