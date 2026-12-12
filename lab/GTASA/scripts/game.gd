extends Node3D

const PlayerScript = preload("res://scripts/player.gd")
const VehicleScript = preload("res://scripts/vehicle.gd")

var player: PlayerController
var traffic: Array[DriveableVehicle] = []
var police_units: Array[DriveableVehicle] = []
var pedestrians: Array[CharacterBody3D] = []
var wanted_level := 0
var health := 100
var money := 350
var mission_index := 0
var mission_stage := 0
var mission_marker: Node3D
var hud: Label
var mission_hud: Label
var wanted_hud: Label
var prompt_hud: Label
var cash_hud: Label
var status_hud: Label
var wanted_decay := 0.0
var crash_cooldown := 0.0
var play_time := 0.0
var save_path := "user://southside_save.cfg"

var missions: Array[Dictionary] = [
    {"name":"THE MEET","stage":"Meet the mechanic at the garage.","checkpoints":[Vector3(0,0,-55)],"reward":150},
    {"name":"PARTS RUN","stage":"Collect the engine parts, then return to the garage.","checkpoints":[Vector3(68,0,-55),Vector3(0,0,-55)],"reward":300},
    {"name":"HOT DELIVERY","stage":"Take the package to East Market, then reach the safehouse.","checkpoints":[Vector3(-68,0,55),Vector3(68,0,55)],"reward":550},
    {"name":"FARE DEAL","stage":"Pick up the passenger at the park and drop them at the station.","checkpoints":[Vector3(0,0,55),Vector3(-68,0,-55)],"reward":400},
    {"name":"STREET CIRCUIT","stage":"Complete the city time trial through three checkpoints.","checkpoints":[Vector3(-68,0,-55),Vector3(68,0,-55),Vector3(68,0,55)],"reward":900}
]

func _ready() -> void:
    _setup_world()
    _build_city()
    _spawn_player()
    _spawn_traffic()
    _spawn_pedestrians()
    _spawn_police()
    _build_mission_marker()
    _build_hud()
    _load_game()
    _refresh_mission_marker()
    _update_hud()

func _setup_world() -> void:
    var world := WorldEnvironment.new()
    var environment := Environment.new()
    environment.background_mode = Environment.BG_SKY
    environment.sky = Sky.new()
    environment.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
    environment.ambient_light_color = Color(0.66,0.72,0.81)
    environment.ambient_light_energy = 0.7
    environment.tonemap_mode = Environment.TONE_MAPPER_FILMIC
    world.environment = environment
    add_child(world)
    var sun := DirectionalLight3D.new()
    sun.rotation_degrees = Vector3(-48,-28,0)
    sun.light_energy = 1.2
    sun.shadow_enabled = true
    add_child(sun)

func _material(color: Color, roughness := 0.9) -> StandardMaterial3D:
    var material := StandardMaterial3D.new()
    material.albedo_color = color
    material.roughness = roughness
    return material

func _add_box(parent: Node3D, size: Vector3, position: Vector3, color: Color, solid := true) -> MeshInstance3D:
    var instance := MeshInstance3D.new()
    var mesh := BoxMesh.new()
    mesh.size = size
    instance.mesh = mesh
    instance.position = position
    instance.material_override = _material(color)
    parent.add_child(instance)
    if solid:
        var body := StaticBody3D.new()
        body.position = position
        var collision := CollisionShape3D.new()
        var shape := BoxShape3D.new()
        shape.size = size
        collision.shape = shape
        body.add_child(collision)
        parent.add_child(body)
    return instance

func _build_city() -> void:
    _add_box(self,Vector3(280,1,280),Vector3(0,-0.65,0),Color(0.27,0.34,0.27))
    for grid in range(-4,5):
        var road := float(grid)*34.0
        _add_box(self,Vector3(280,0.09,12),Vector3(0,-0.04,road),Color(0.105,0.115,0.12),false)
        _add_box(self,Vector3(12,0.09,280),Vector3(road,-0.035,0),Color(0.105,0.115,0.12),false)
        for mark in range(-8,9):
            var lane := float(mark)*16.0
            _add_box(self,Vector3(4.2,0.035,0.13),Vector3(lane,0.025,road+3.4),Color(0.88,0.78,0.53),false)
            _add_box(self,Vector3(0.13,0.035,4.2),Vector3(road+3.4,0.025,lane),Color(0.88,0.78,0.53),false)
    var palette := [Color(0.66,0.55,0.43),Color(0.49,0.54,0.58),Color(0.72,0.65,0.52),Color(0.43,0.48,0.50),Color(0.65,0.46,0.36),Color(0.72,0.70,0.62)]
    var rng := RandomNumberGenerator.new()
    rng.seed = 8521
    for gx in range(-3,4):
        for gz in range(-3,4):
            if abs(gx)<=1 and abs(gz)<=1:
                continue
            var base := Vector3(float(gx)*34.0+rng.randf_range(-4.5,4.5),0,float(gz)*34.0+rng.randf_range(-4.5,4.5))
            var width := rng.randf_range(11,17)
            var depth := rng.randf_range(11,17)
            var height := rng.randf_range(9,30)
            _add_box(self,Vector3(width,height,depth),base+Vector3(0,height/2,0),palette[rng.randi_range(0,palette.size()-1)])
            _add_box(self,Vector3(width+0.25,0.35,depth+0.25),base+Vector3(0,height+0.15,0),Color(0.24,0.26,0.28))
            for floor_number in range(1,int(height/3.3)):
                _add_box(self,Vector3(width*0.76,0.82,0.08),base+Vector3(0,float(floor_number)*3.25,depth/2+0.05),Color(0.13,0.19,0.23),false)
    _add_box(self,Vector3(22,0.12,22),Vector3(0,0.05,-55),Color(0.16,0.32,0.18),false)
    _add_box(self,Vector3(14,5.5,9),Vector3(0,2.75,-79),Color(0.54,0.38,0.25))
    _add_box(self,Vector3(8,3.1,0.22),Vector3(0,1.6,-74.35),Color(0.12,0.13,0.14),false)
    _add_box(self,Vector3(18,0.12,18),Vector3(0,0.05,55),Color(0.18,0.36,0.20),false)

func _spawn_player() -> void:
    player = PlayerScript.new()
    player.position = Vector3(0,1.2,5)
    add_child(player)

func _make_vehicle(position: Vector3, color: Color, police := false) -> DriveableVehicle:
    var car: DriveableVehicle = VehicleScript.new()
    car.position = position
    car.is_police = police
    add_child(car)
    var body := MeshInstance3D.new()
    var body_mesh := BoxMesh.new()
    body_mesh.size = Vector3(1.85,0.72,4.05)
    body.mesh = body_mesh
    body.position.y = 0.7
    body.material_override = _material(color,0.55)
    car.add_child(body)
    var cabin := MeshInstance3D.new()
    var cabin_mesh := BoxMesh.new()
    cabin_mesh.size = Vector3(1.48,0.58,1.9)
    cabin.mesh = cabin_mesh
    cabin.position = Vector3(0,1.32,-0.15)
    cabin.material_override = _material(Color(0.13,0.17,0.19),0.5)
    car.add_child(cabin)
    for side in [-1.0,1.0]:
        for front in [-1.0,1.0]:
            var wheel := MeshInstance3D.new()
            var wheel_mesh := CylinderMesh.new()
            wheel_mesh.top_radius = 0.34
            wheel_mesh.bottom_radius = 0.34
            wheel_mesh.height = 0.22
            wheel.mesh = wheel_mesh
            wheel.rotation.z = PI/2
            wheel.position = Vector3(side*0.96,0.38,front*1.28)
            wheel.material_override = _material(Color(0.045,0.05,0.055))
            car.add_child(wheel)
    if police:
        var lightbar := MeshInstance3D.new()
        var light_mesh := BoxMesh.new()
        light_mesh.size = Vector3(0.92,0.16,0.32)
        lightbar.mesh = light_mesh
        lightbar.position = Vector3(0,1.68,-0.15)
        lightbar.material_override = _material(Color(0.12,0.25,0.95),0.3)
        car.add_child(lightbar)
    return car

func _spawn_traffic() -> void:
    var colors := [Color(0.65,0.12,0.08),Color(0.12,0.25,0.62),Color(0.74,0.70,0.55),Color(0.18,0.18,0.19),Color(0.62,0.62,0.60),Color(0.18,0.42,0.35)]
    for index in range(12):
        var z := -110.0+float(index%6)*40.0
        var x := -110.0+float(index)*20.0
        var car := _make_vehicle(Vector3(x,0,z),colors[index%colors.size()])
        car.rotation.y = PI/2 if index%2==0 else -PI/2
        car.speed = 4.0+float(index%4)*1.4
        traffic.append(car)

func _spawn_pedestrians() -> void:
    for index in range(14):
        var person := CharacterBody3D.new()
        person.position = Vector3(-90.0+float(index)*13.0,0.05,-18.0 if index%2==0 else 18.0)
        var collision := CollisionShape3D.new()
        var shape := CapsuleShape3D.new()
        shape.radius = 0.28
        shape.height = 1.65
        collision.shape = shape
        collision.position.y = 0.82
        person.add_child(collision)
        var visual := MeshInstance3D.new()
        var capsule := CapsuleMesh.new()
        capsule.radius = 0.28
        capsule.height = 1.65
        visual.mesh = capsule
        visual.position.y = 0.82
        visual.material_override = _material(Color(0.25+float(index%3)*0.15,0.28,0.34+float(index%2)*0.15))
        person.add_child(visual)
        add_child(person)
        pedestrians.append(person)

func _spawn_police() -> void:
    var cop := _make_vehicle(Vector3(26,0,22),Color(0.07,0.09,0.13),true)
    cop.rotation.y = PI
    police_units.append(cop)

func _build_mission_marker() -> void:
    mission_marker = Node3D.new()
    add_child(mission_marker)
    var ring := MeshInstance3D.new()
    var ring_mesh := CylinderMesh.new()
    ring_mesh.top_radius = 2.3
    ring_mesh.bottom_radius = 2.3
    ring_mesh.height = 0.12
    ring.mesh = ring_mesh
    ring.position.y = 0.15
    ring.material_override = _material(Color(0.95,0.78,0.12,0.75),0.4)
    mission_marker.add_child(ring)
    var beam_instance := MeshInstance3D.new()
    var beam := CylinderMesh.new()
    beam.top_radius = 0.15
    beam.bottom_radius = 0.65
    beam.height = 3.5
    beam_instance.mesh = beam
    beam_instance.position.y = 1.9
    var glow := _material(Color(0.95,0.72,0.08,0.35),0.35)
    glow.emission_enabled = true
    glow.emission = Color(0.75,0.42,0.02)
    beam_instance.material_override = glow
    mission_marker.add_child(beam_instance)

func _label(parent: Node, position: Vector2, size: Vector2, font_size: int, color: Color) -> Label:
    var label := Label.new()
    label.position = position
    label.size = size
    label.add_theme_font_size_override("font_size",font_size)
    label.add_theme_color_override("font_color",color)
    parent.add_child(label)
    return label

func _build_hud() -> void:
    var layer := CanvasLayer.new()
    add_child(layer)
    var panel := ColorRect.new()
    panel.color = Color(0.025,0.035,0.045,0.82)
    panel.position = Vector2(18,18)
    panel.size = Vector2(350,132)
    layer.add_child(panel)
    hud = _label(layer,Vector2(32,26),Vector2(330,110),17,Color(0.93,0.94,0.9))
    mission_hud = _label(layer,Vector2(24,160),Vector2(620,78),19,Color(1.0,0.84,0.42))
    wanted_hud = _label(layer,Vector2(1030,22),Vector2(230,42),29,Color(0.42,0.72,1.0))
    cash_hud = _label(layer,Vector2(1030,66),Vector2(230,35),22,Color(0.35,0.95,0.48))
    status_hud = _label(layer,Vector2(1030,105),Vector2(230,32),16,Color(0.95,0.95,0.95))
    prompt_hud = _label(layer,Vector2(300,656),Vector2(680,35),17,Color.WHITE)
    prompt_hud.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
    var reticle := _label(layer,Vector2(631,340),Vector2(24,24),20,Color(1,1,1,0.55))
    reticle.text = "+"

func _process(delta: float) -> void:
    play_time += delta
    crash_cooldown = maxf(0.0,crash_cooldown-delta)
    mission_marker.rotation.y += delta*0.7
    _update_traffic(delta)
    _update_pedestrians(delta)
    _update_police(delta)
    _check_mission()
    _update_hud()
    _handle_interaction()
    if Input.is_key_pressed(KEY_F5) and Input.is_key_pressed(KEY_CTRL):
        _save_game()

func _handle_interaction() -> void:
    if player.driving:
        prompt_hud.text = "WASD Drive   •   F Exit   •   H Horn   •   ESC Mouse"
        if Input.is_action_just_pressed("interact"):
            _exit_vehicle()
        if Input.is_action_just_pressed("horn"):
            _flash_status("HONK!")
    else:
        var nearby := _nearest_vehicle()
        if nearby != null:
            prompt_hud.text = "F  Enter vehicle     •     SHIFT Sprint     •     SPACE Jump"
            if Input.is_action_just_pressed("interact"):
                _enter_vehicle(nearby)
        else:
            prompt_hud.text = "WASD Move   •   SHIFT Run   •   SPACE Jump   •   F Enter vehicle"
    if Input.is_key_pressed(KEY_F6) and wanted_level == 0:
        wanted_level = 1
        _flash_status("POLICE ALERT")

func _nearest_vehicle() -> DriveableVehicle:
    var nearest: DriveableVehicle = null
    var limit := 4.5
    for car in traffic:
        if not is_instance_valid(car):
            continue
        var distance := player.global_position.distance_to(car.global_position)
        if distance < limit:
            limit = distance
            nearest = car
    return nearest

func _enter_vehicle(car: DriveableVehicle) -> void:
    player.enter_vehicle(car)
    car.driver = player

func _exit_vehicle() -> void:
    var car := player.current_vehicle
    if not is_instance_valid(car):
        return
    var exit_position := car.global_position+car.global_transform.basis.x*2.3+Vector3.UP*0.25
    car.driver = null
    car.speed *= 0.35
    player.exit_vehicle(exit_position)

func _update_traffic(delta: float) -> void:
    for car in traffic:
        if not is_instance_valid(car) or car.driver != null:
            continue
        car.global_position += -car.global_transform.basis.z*car.speed*delta
        if abs(car.global_position.x)>132.0 or abs(car.global_position.z)>132.0:
            car.global_position = Vector3(-car.global_position.x*0.82,0,-car.global_position.z*0.82)
        for other in traffic:
            if other==car or not is_instance_valid(other):
                continue
            if car.global_position.distance_to(other.global_position)<2.6:
                car.speed = maxf(2.0,car.speed*0.85)
    if player.driving and is_instance_valid(player.current_vehicle) and crash_cooldown<=0.0:
        var driven := player.current_vehicle
        if absf(driven.speed)>13.0:
            for other in traffic:
                if other!=driven and driven.global_position.distance_to(other.global_position)<2.7:
                    wanted_level = mini(5,wanted_level+1)
                    crash_cooldown = 18.0
                    wanted_decay = 0.0
                    _flash_status("TRAFFIC COLLISION - POLICE ALERT")
                    break

func _update_pedestrians(delta: float) -> void:
    for index in range(pedestrians.size()):
        var person := pedestrians[index]
        var direction := Vector3.RIGHT if index%2==0 else Vector3.LEFT
        person.global_position += direction*0.75*delta
        if abs(person.global_position.x)>112.0:
            person.global_position.x = -person.global_position.x*0.8

func _update_police(delta: float) -> void:
    if wanted_level<=0:
        return
    wanted_decay += delta
    var target: Node3D = player.current_vehicle if player.driving and is_instance_valid(player.current_vehicle) else player
    for cop in police_units:
        cop.ai_target = target
        if cop.global_position.distance_to(target.global_position)<3.0:
            _flash_status("YOU WERE STOPPED - $100 FINE")
            money = max(0,money-100)
            wanted_level = 0
            health = max(35,health)
            if player.driving:
                _exit_vehicle()
            player.global_position = Vector3(0,1.2,5)
            cop.global_position = Vector3(26,0,22)
    if wanted_decay>55.0:
        wanted_level = max(0,wanted_level-1)
        wanted_decay = 0.0

func _check_mission() -> void:
    if mission_index>=missions.size():
        return
    var position := player.current_vehicle.global_position if player.driving and is_instance_valid(player.current_vehicle) else player.global_position
    var mission: Dictionary = missions[mission_index]
    var checkpoints: Array = mission.checkpoints
    var checkpoint: Vector3 = checkpoints[mission_stage]
    if position.distance_to(checkpoint)<=8.0:
        mission_stage += 1
        if mission_stage>=checkpoints.size():
            money += int(mission.reward)
            _flash_status("MISSION COMPLETE  +$%d" % int(mission.reward))
            mission_index += 1
            mission_stage = 0
            _save_game()
        else:
            _flash_status("CHECKPOINT %d / %d" % [mission_stage+1,checkpoints.size()])
        _refresh_mission_marker()

func _refresh_mission_marker() -> void:
    if mission_index>=missions.size():
        mission_marker.visible = false
        return
    mission_marker.visible = true
    var checkpoints: Array = missions[mission_index].checkpoints
    mission_stage = clampi(mission_stage,0,checkpoints.size()-1)
    mission_marker.global_position = checkpoints[mission_stage]

func _update_hud() -> void:
    if hud==null:
        return
    hud.text = "SOUTHSIDE STORIES\nHEALTH  %d / 100\nDISTRICT  EAST LOS SANTOS\nTIME  %02d:%02d" % [health,int(play_time/60.0)%24,int(play_time)%60]
    var stars := ""
    for star in range(wanted_level):
        stars += "★ "
    wanted_hud.text = stars
    cash_hud.text = "$%06d" % money
    status_hud.text = "5 MISSIONS" if mission_index<missions.size() else "STORY COMPLETE"
    if mission_index<missions.size():
        var mission: Dictionary = missions[mission_index]
        var checkpoints: Array = mission.checkpoints
        mission_hud.text = "MISSION %02d  •  %s  (%d/%d)\n%s" % [mission_index+1,mission.name,mission_stage+1,checkpoints.size(),mission.stage]
    else:
        mission_hud.text = "STORY COMPLETE  •  Free roam unlocked.\nExplore the city, drive around and earn cash."

func _flash_status(message: String) -> void:
    if status_hud!=null:
        status_hud.text = message

func _save_game() -> void:
    var config := ConfigFile.new()
    config.set_value("progress","mission_index",mission_index)
    config.set_value("progress","mission_stage",mission_stage)
    config.set_value("progress","money",money)
    config.set_value("progress","health",health)
    config.save(save_path)

func _load_game() -> void:
    var config := ConfigFile.new()
    if config.load(save_path)!=OK:
        return
    mission_index = clampi(int(config.get_value("progress","mission_index",0)),0,missions.size())
    mission_stage = int(config.get_value("progress","mission_stage",0))
    money = int(config.get_value("progress","money",money))
    health = int(config.get_value("progress","health",health))
    if mission_index<missions.size():
        mission_stage = clampi(mission_stage,0,missions[mission_index].checkpoints.size()-1)
