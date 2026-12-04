shader_type spatial;

void fragment() {
	float grain = fract(sin(dot(UV * 1800.0, vec2(12.9898, 78.233))) * 43758.5453);
	float streak = sin(UV.x * 420.0 + UV.y * 17.0) * 0.018;
	float value = 0.048 + grain * 0.018 + streak;
	ALBEDO = vec3(value * 0.82, value * 0.94, value * 1.05);
	METALLIC = 0.12;
	ROUGHNESS = 0.68;
}
