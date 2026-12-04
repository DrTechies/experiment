extends Node3D

const CityGenerator = preload("res://scripts/city_generator.gd")
const PlayerController = preload("res://scripts/player.gd")
const VehicleController = preload("res://scripts/vehicle.gd")

var player: CharacterBody3D
var vehicle: CharacterBody3D
var hud: Label
var hint: Label
var in_vehicle := false

func _ready() -> void:
	_setup_input()
	_setup_world()
	var city = CityGenerator.new()
	add_child(city)
	city.generate_city()
	player = PlayerController.new()
	add_child(player)
	player.global_position = Vector3(34.0, 2.0, 14.0)
	vehicle = VehicleController.new()
	add_child(vehicle)
	vehicle.global_position = Vector3(39.0, 1.0, 8.0)
	_setup_hud()
	Input.mouse_mode = Input.MOUSE_MODE_CAPTURED

func _setup_input() -> void:
	_add_key_action("move_forward", KEY_W)
	_add_key_action("move_backward", KEY_S)
	_add_key_action("move_left", KEY_A)
	_add_key_action("move_right", KEY_D)
	_add_key_action("jump", KEY_SPACE)
	_add_key_action("interact", KEY_E)
	_add_key_action("sprint", KEY_SHIFT)
	_add_key_action("escape", KEY_ESCAPE)

func _add_key_action(action: String, key: Key) -> void:
	if not InputMap.has_action(action):
		InputMap.add_action(action)
	var event := InputEventKey.new()
	event.physical_keycode = key
	InputMap.action_add_event(action, event)

func _setup_world() -> void:
	var world := WorldEnvironment.new()
	var environment := Environment.new()
	environment.background_mode = Environment.BG_SKY
	var sky := Sky.new()
	var sky_material := ProceduralSkyMaterial.new()
	sky_material.sky_top_color = Color(0.055, 0.16, 0.28)
	sky_material.sky_horizon_color = Color(0.78, 0.52, 0.34)
	sky_material.ground_bottom_color = Color(0.035, 0.055, 0.075)
	sky_material.ground_horizon_color = Color(0.28, 0.23, 0.20)
	sky_material.sun_angle_max = 18.0
	sky.sky_material = sky_material
	environment.sky = sky
	environment.ambient_light_source = Environment.AMBIENT_SOURCE_SKY
	environment.ambient_light_energy = 0.72
	environment.tonemap_mode = Environment.TONE_MAPPER_FILMIC
	environment.glow_enabled = true
	environment.glow_intensity = 0.28
	environment.glow_bloom = 0.08
	environment.fog_enabled = true
	environment.fog_light_color = Color(0.54, 0.48, 0.43)
	environment.fog_density = 0.0018
	world.environment = environment
	add_child(world)

	var sun := DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-42.0, -28.0, 0.0)
	sun.light_color = Color(1.0, 0.79, 0.61)
	sun.light_energy = 1.45
	sun.shadow_enabled = true
	sun.directional_shadow_max_distance = 180.0
	add_child(sun)

func _setup_hud() -> void:
	var layer := CanvasLayer.new()
	add_child(layer)
	hud = Label.new()
	hud.position = Vector2(28, 24)
	hud.add_theme_font_size_override("font_size", 17)
	hud.add_theme_color_override("font_color", Color(0.91, 0.95, 1.0))
	hud.add_theme_color_override("font_shadow_color", Color(0.02, 0.04, 0.07, 0.9))
	hud.add_theme_constant_override("shadow_offset_x", 2)
	hud.add_theme_constant_override("shadow_offset_y", 2)
	layer.add_child(hud)
	hint = Label.new()
	hint.anchor_left = 0.5
	hint.anchor_right = 0.5
	hint.anchor_top = 1.0
	hint.anchor_bottom = 1.0
	hint.offset_left = -260
	hint.offset_right = 260
	hint.offset_top = -72
	hint.offset_bottom = -30
	hint.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	hint.add_theme_font_size_override("font_size", 16)
	hint.add_theme_color_override("font_color", Color(1.0, 0.88, 0.65))
	layer.add_child(hint)

func _process(_delta: float) -> void:
	if Input.is_action_just_pressed("escape"):
		Input.mouse_mode = Input.MOUSE_MODE_VISIBLE if Input.mouse_mode == Input.MOUSE_MODE_CAPTURED else Input.MOUSE_MODE_CAPTURED
	if Input.is_action_just_pressed("interact"):
		_toggle_vehicle()
	var near_car := not in_vehicle and player.global_position.distance_to(vehicle.global_position) < 6.5
	if in_vehicle:
		hud.text = "LEONIDA DISTRICT  /  FREE ROAM\nDRIVING  •  %.0f km/h\nWASD drive   E exit   Mouse look" % (vehicle.get_speed_kmh())
		hint.text = "E  •  EXIT VEHICLE"
	elif near_car:
		hud.text = "LEONIDA DISTRICT  /  FREE ROAM\nWASD move   SHIFT sprint   SPACE jump   Mouse look"
		hint.text = "E  •  ENTER VEHICLE"
	else:
		hud.text = "LEONIDA DISTRICT  /  FREE ROAM\nWASD move   SHIFT sprint   SPACE jump   E enter vehicle"
		hint.text = "EXPLORE THE CITY"

func _toggle_vehicle() -> void:
	if not is_instance_valid(player) or not is_instance_valid(vehicle):
		return
	if in_vehicle:
		player.global_position = vehicle.global_position + vehicle.global_basis.x * 2.5 + Vector3.UP
		player.set_control_enabled(true)
		vehicle.set_driver_enabled(false)
		in_vehicle = false
	elif player.global_position.distance_to(vehicle.global_position) < 6.5:
		player.set_control_enabled(false)
		vehicle.set_driver_enabled(true)
		in_vehicle = true
