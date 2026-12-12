extends CharacterBody3D
class_name DriveableVehicle

var driver: PlayerController
var speed := 0.0
var max_speed := 25.0
var acceleration := 13.0
var brake_power := 22.0
var steering := 0.0
var is_police := false
var ai_target: Node3D

func _ready() -> void:
    var shape := BoxShape3D.new()
    shape.size = Vector3(1.9, 1.15, 4.2)
    var collider := CollisionShape3D.new()
    collider.shape = shape
    collider.position.y = 0.65
    add_child(collider)

func _physics_process(delta: float) -> void:
    if driver != null:
        var throttle := Input.get_action_strength("move_forward") - Input.get_action_strength("move_back")
        var steer_input := Input.get_action_strength("move_right") - Input.get_action_strength("move_left")
        if throttle > 0.0:
            speed = move_toward(speed, max_speed, acceleration * delta)
        elif throttle < 0.0:
            speed = move_toward(speed, -max_speed * 0.3, brake_power * delta)
        else:
            speed = move_toward(speed, 0.0, 4.5 * delta)
        steering = move_toward(steering, steer_input, delta * 4.0)
        rotation.y -= steering * sign(speed) * min(abs(speed) / 8.0, 1.0) * delta * 1.65
        var forward := -global_transform.basis.z
        velocity.x = forward.x * speed
        velocity.z = forward.z * speed
        velocity.y -= 20.0 * delta
        move_and_slide()
        if get_slide_collision_count() > 0:
            speed *= 0.72
    elif is_police and is_instance_valid(ai_target):
        var target_position := ai_target.global_position
        var direction := target_position - global_position
        direction.y = 0.0
        if direction.length() > 3.5:
            look_at(Vector3(target_position.x, global_position.y, target_position.z), Vector3.UP)
            global_position += -global_transform.basis.z * 8.0 * delta
