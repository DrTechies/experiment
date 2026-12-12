extends CharacterBody3D
class_name PlayerController

@export var walk_speed := 5.2
@export var sprint_speed := 8.5
@export var jump_velocity := 5.2
@export var gravity := 18.0

var driving := false
var current_vehicle: DriveableVehicle
var visual: Node3D
var camera_pivot: Node3D
var yaw := 0.0
var pitch := -0.14
var mouse_sensitivity := 0.0022

func _ready() -> void:
    name = "Player"
    var shape := CapsuleShape3D.new()
    shape.radius = 0.34
    shape.height = 1.8
    var collider := CollisionShape3D.new()
    collider.shape = shape
    collider.position.y = 0.9
    add_child(collider)

    visual = Node3D.new()
    visual.name = "PlayerVisual"
    add_child(visual)
    if ResourceLoader.exists("res://assets/cj.obj"):
        var model = load("res://assets/cj.obj")
        if model is Mesh:
            var instance := MeshInstance3D.new()
            instance.mesh = model
            instance.scale = Vector3(0.025, 0.025, 0.025)
            visual.add_child(instance)
        else:
            _make_original_avatar()
    else:
        _make_original_avatar()

    camera_pivot = Node3D.new()
    camera_pivot.position.y = 1.55
    add_child(camera_pivot)
    var spring := SpringArm3D.new()
    spring.spring_length = 5.2
    spring.margin = 0.2
    camera_pivot.add_child(spring)
    var camera := Camera3D.new()
    camera.current = true
    camera.fov = 72.0
    spring.add_child(camera)
    Input.mouse_mode = Input.MOUSE_MODE_CAPTURED

func _part(mesh: Mesh, pos: Vector3, color: Color) -> void:
    var instance := MeshInstance3D.new()
    instance.mesh = mesh
    instance.position = pos
    var material := StandardMaterial3D.new()
    material.albedo_color = color
    instance.material_override = material
    visual.add_child(instance)

func _make_original_avatar() -> void:
    var torso := CapsuleMesh.new()
    torso.radius = 0.29
    torso.height = 0.88
    _part(torso, Vector3(0, 1.05, 0), Color(0.12, 0.24, 0.34))
    var head := SphereMesh.new()
    head.radius = 0.22
    head.height = 0.44
    _part(head, Vector3(0, 1.72, 0), Color(0.48, 0.31, 0.22))
    for side in [-1.0, 1.0]:
        var arm := CapsuleMesh.new()
        arm.radius = 0.105
        arm.height = 0.72
        _part(arm, Vector3(side * 0.37, 1.05, 0), Color(0.48, 0.31, 0.22))
        var leg := CapsuleMesh.new()
        leg.radius = 0.13
        leg.height = 0.82
        _part(leg, Vector3(side * 0.16, 0.42, 0), Color(0.10, 0.13, 0.18))
        var shoe := BoxMesh.new()
        shoe.size = Vector3(0.25, 0.13, 0.38)
        _part(shoe, Vector3(side * 0.16, 0.08, -0.07), Color(0.035, 0.035, 0.04))

func _unhandled_input(event: InputEvent) -> void:
    if event is InputEventMouseMotion and Input.mouse_mode == Input.MOUSE_MODE_CAPTURED:
        yaw -= event.relative.x * mouse_sensitivity
        pitch = clamp(pitch - event.relative.y * mouse_sensitivity, -0.72, 0.35)
        rotation.y = yaw
        camera_pivot.rotation.x = pitch
    elif event is InputEventKey and event.pressed and event.keycode == KEY_ESCAPE:
        Input.mouse_mode = Input.MOUSE_MODE_VISIBLE
    elif event is InputEventMouseButton and event.pressed:
        Input.mouse_mode = Input.MOUSE_MODE_CAPTURED

func _physics_process(delta: float) -> void:
    if driving:
        return
    if not is_on_floor():
        velocity.y -= gravity * delta
    elif Input.is_action_just_pressed("jump"):
        velocity.y = jump_velocity
    var axis := Input.get_vector("move_left", "move_right", "move_forward", "move_back")
    var direction := (transform.basis * Vector3(axis.x, 0.0, axis.y)).normalized()
    var speed := sprint_speed if Input.is_action_pressed("sprint") else walk_speed
    if direction.length() > 0.05:
        velocity.x = direction.x * speed
        velocity.z = direction.z * speed
        visual.rotation.y = lerp_angle(visual.rotation.y, atan2(direction.x, direction.z), delta * 10.0)
    else:
        velocity.x = move_toward(velocity.x, 0.0, walk_speed * 7.0 * delta)
        velocity.z = move_toward(velocity.z, 0.0, walk_speed * 7.0 * delta)
    move_and_slide()

func enter_vehicle(vehicle: DriveableVehicle) -> void:
    driving = true
    current_vehicle = vehicle
    visible = false
    velocity = Vector3.ZERO

func exit_vehicle(at_position: Vector3) -> void:
    driving = false
    current_vehicle = null
    global_position = at_position
    visible = true
