extends CharacterBody3D

const WALK_SPEED := 7.2
const SPRINT_SPEED := 11.5
const JUMP_VELOCITY := 6.8
const MOUSE_SENSITIVITY := 0.0022

var camera_pivot: Node3D
var camera: Camera3D
var gravity: float = ProjectSettings.get_setting("physics/3d/default_gravity")

func _ready() -> void:
	name = "Player"
	var collider := CollisionShape3D.new()
	var capsule := CapsuleShape3D.new()
	capsule.radius = 0.42
	capsule.height = 1.85
	collider.shape = capsule
	collider.position.y = 0.93
	add_child(collider)

	var body_mesh := MeshInstance3D.new()
	var capsule_mesh := CapsuleMesh.new()
	capsule_mesh.radius = 0.40
	capsule_mesh.height = 1.82
	body_mesh.mesh = capsule_mesh
	body_mesh.position.y = 0.93
	var body_material := StandardMaterial3D.new()
	body_material.albedo_color = Color(0.10, 0.25, 0.36)
	body_material.metallic = 0.08
	body_material.roughness = 0.55
	body_mesh.material_override = body_material
	add_child(body_mesh)

	camera_pivot = Node3D.new()
	camera_pivot.position = Vector3(0, 1.48, 0)
	add_child(camera_pivot)
	var arm := SpringArm3D.new()
	arm.spring_length = 6.2
	arm.margin = 0.18
	camera_pivot.add_child(arm)
	camera = Camera3D.new()
	camera.fov = 76.0
	arm.add_child(camera)
	camera.current = true

func _unhandled_input(event: InputEvent) -> void:
	if not is_physics_processing():
		return
	if event is InputEventMouseMotion and Input.mouse_mode == Input.MOUSE_MODE_CAPTURED:
		camera_pivot.rotate_y(-event.relative.x * MOUSE_SENSITIVITY)
		camera_pivot.rotation.x = clamp(camera_pivot.rotation.x - event.relative.y * MOUSE_SENSITIVITY, -0.82, 0.36)

func _physics_process(delta: float) -> void:
	if not is_on_floor():
		velocity.y -= gravity * delta
	if Input.is_action_just_pressed("jump") and is_on_floor():
		velocity.y = JUMP_VELOCITY

	var input_vector := Input.get_vector("move_left", "move_right", "move_forward", "move_backward")
	var basis := camera_pivot.global_basis
	var direction := basis * Vector3(input_vector.x, 0.0, input_vector.y)
	direction.y = 0.0
	direction = direction.normalized()
	var speed := SPRINT_SPEED if Input.is_action_pressed("sprint") else WALK_SPEED
	if direction.length() > 0.01:
		velocity.x = move_toward(velocity.x, direction.x * speed, 30.0 * delta)
		velocity.z = move_toward(velocity.z, direction.z * speed, 30.0 * delta)
		rotation.y = lerp_angle(rotation.y, atan2(-direction.x, -direction.z), 12.0 * delta)
	else:
		velocity.x = move_toward(velocity.x, 0.0, 26.0 * delta)
		velocity.z = move_toward(velocity.z, 0.0, 26.0 * delta)
	move_and_slide()

func set_control_enabled(enabled: bool) -> void:
	set_physics_process(enabled)
	visible = enabled
	if camera:
		camera.current = enabled
