extends CharacterBody3D

var camera: Camera3D
var speed := 0.0
var driver_enabled := false
var steering := 0.0
const MAX_SPEED := 34.0
const REVERSE_SPEED := 12.0

func _ready() -> void:
	name = "SportsCar"
	var collider := CollisionShape3D.new()
	var shape := BoxShape3D.new()
	shape.size = Vector3(2.15, 1.05, 4.35)
	collider.shape = shape
	collider.position.y = 0.72
	add_child(collider)

	_add_box(Vector3(0, 0.75, 0), Vector3(2.1, 0.62, 4.25), Color(0.68, 0.18, 0.095), 0.42, 0.25)
	_add_box(Vector3(0, 1.35, -0.28), Vector3(1.72, 0.72, 2.05), Color(0.055, 0.15, 0.19), 0.72, 0.12)
	_add_box(Vector3(0, 1.02, -2.04), Vector3(1.82, 0.12, 0.08), Color(0.95, 0.83, 0.58), 0.0, 0.18)
	_add_box(Vector3(0, 1.02, 2.04), Vector3(1.82, 0.12, 0.08), Color(0.9, 0.08, 0.045), 0.0, 0.1)
	for x in [-1.04, 1.04]:
		for z in [-1.38, 1.38]:
			var wheel := MeshInstance3D.new()
			var mesh := CylinderMesh.new()
			mesh.top_radius = 0.43
			mesh.bottom_radius = 0.43
			mesh.height = 0.24
			wheel.mesh = mesh
			wheel.rotation.z = PI / 2.0
			wheel.position = Vector3(x, 0.43, z)
			var rubber := StandardMaterial3D.new()
			rubber.albedo_color = Color(0.025, 0.03, 0.035)
			rubber.roughness = 0.92
			wheel.material_override = rubber
			add_child(wheel)
	var pivot := Node3D.new()
	pivot.position = Vector3(0, 2.15, 0.25)
	add_child(pivot)
	var arm := SpringArm3D.new()
	arm.spring_length = 8.4
	arm.rotation.x = -0.12
	pivot.add_child(arm)
	camera = Camera3D.new()
	camera.fov = 78.0
	arm.add_child(camera)
	camera.current = false

func _add_box(pos: Vector3, size: Vector3, color: Color, metallic: float, roughness: float) -> void:
	var mesh_instance := MeshInstance3D.new()
	var mesh := BoxMesh.new()
	mesh.size = size
	mesh_instance.mesh = mesh
	mesh_instance.position = pos
	var material := StandardMaterial3D.new()
	material.albedo_color = color
	material.metallic = metallic
	material.roughness = roughness
	mesh_instance.material_override = material
	add_child(mesh_instance)

func _physics_process(delta: float) -> void:
	if not driver_enabled:
		return
	var throttle := Input.get_action_strength("move_forward") - Input.get_action_strength("move_backward")
	var turn := Input.get_action_strength("move_left") - Input.get_action_strength("move_right")
	speed = move_toward(speed, throttle * (MAX_SPEED if throttle >= 0.0 else REVERSE_SPEED), (20.0 if throttle != 0.0 else 7.0) * delta)
	steering = move_toward(steering, turn, 3.5 * delta)
	if abs(speed) > 0.25:
		rotation.y += steering * sign(speed) * clamp(abs(speed) / 10.0, 0.15, 1.0) * 1.45 * delta
	var forward := -global_basis.z
	velocity.x = forward.x * speed
	velocity.z = forward.z * speed
	velocity.y -= 18.0 * delta
	move_and_slide()
	if is_on_floor():
		velocity.y = 0.0

func set_driver_enabled(enabled: bool) -> void:
	driver_enabled = enabled
	set_physics_process(enabled)
	camera.current = enabled
	if not enabled:
		speed = 0.0

func get_speed_kmh() -> float:
	return abs(speed) * 3.6
