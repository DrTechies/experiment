extends Node3D

const GRID := 7
const BLOCK_SPACING := 68.0
const ROAD_WIDTH := 17.0

var rng := RandomNumberGenerator.new()
var glass_material: StandardMaterial3D
var asphalt_material: ShaderMaterial

func generate_city() -> void:
	rng.seed = 7132026
	_make_materials()
	_make_ground()
	_make_roads()
	_make_buildings()
	_make_street_furniture()
	_make_ocean()

func _make_materials() -> void:
	glass_material = StandardMaterial3D.new()
	glass_material.albedo_color = Color(0.035, 0.15, 0.20)
	glass_material.metallic = 0.48
	glass_material.roughness = 0.19
	glass_material.emission_enabled = true
	glass_material.emission = Color(0.015, 0.055, 0.075)
	var shader := load("res://shaders/asphalt.gdshader") as Shader
	asphalt_material = ShaderMaterial.new()
	asphalt_material.shader = shader

func _make_ground() -> void:
	_add_box(Vector3(0, -0.65, 0), Vector3(680, 1.0, 680), Color(0.18, 0.22, 0.17), 0.0, 0.95)
	var ground_body := StaticBody3D.new()
	ground_body.position.y = -0.4
	var ground_shape := CollisionShape3D.new()
	var floor_box := BoxShape3D.new()
	floor_box.size = Vector3(680, 0.5, 680)
	ground_shape.shape = floor_box
	ground_body.add_child(ground_shape)
	add_child(ground_body)
	for i in range(GRID + 1):
		var p := (float(i) - GRID * 0.5) * BLOCK_SPACING
		_add_box(Vector3(p, -0.08, 0), Vector3(ROAD_WIDTH + 5.0, 0.2, 560), Color(0.38, 0.36, 0.31), 0.0, 0.92)
		_add_box(Vector3(0, -0.08, p), Vector3(560, 0.2, ROAD_WIDTH + 5.0), Color(0.38, 0.36, 0.31), 0.0, 0.92)

func _make_roads() -> void:
	for i in range(GRID + 1):
		var p := (float(i) - GRID * 0.5) * BLOCK_SPACING
		_add_road(Vector3(p, 0.035, 0), Vector3(ROAD_WIDTH, 0.12, 560))
		_add_road(Vector3(0, 0.035, p), Vector3(560, 0.12, ROAD_WIDTH))
		for segment in range(14):
			var z := -245.0 + segment * 37.0
			_add_box(Vector3(p, 0.11, z), Vector3(0.16, 0.025, 10.0), Color(0.88, 0.76, 0.52), 0.0, 0.8)
			_add_box(Vector3(z, 0.11, p), Vector3(10.0, 0.025, 0.16), Color(0.88, 0.76, 0.52), 0.0, 0.8)
		for stripe in range(7):
			var off := (float(stripe) - 3.0) * 1.65
			_add_box(Vector3(p + off, 0.13, p - ROAD_WIDTH * 0.34), Vector3(0.95, 0.035, 4.2), Color(0.84, 0.86, 0.83), 0.0, 0.75)
			_add_box(Vector3(p - ROAD_WIDTH * 0.34, 0.13, p + off), Vector3(4.2, 0.035, 0.95), Color(0.84, 0.86, 0.83), 0.0, 0.75)

func _make_buildings() -> void:
	for x in range(GRID):
		for z in range(GRID):
			var cx := (float(x) - (GRID - 1) * 0.5) * BLOCK_SPACING
			var cz := (float(z) - (GRID - 1) * 0.5) * BLOCK_SPACING
			var width := rng.randf_range(34.0, 47.0)
			var depth := rng.randf_range(34.0, 47.0)
			var height := rng.randf_range(22.0, 96.0)
			if rng.randf() < 0.16:
				height = rng.randf_range(105.0, 145.0)
			var palette := [
				Color(0.30, 0.34, 0.37), Color(0.42, 0.34, 0.27),
				Color(0.25, 0.31, 0.33), Color(0.49, 0.43, 0.35),
				Color(0.24, 0.28, 0.32), Color(0.39, 0.32, 0.29)
			]
			var facade: Color = palette[rng.randi_range(0, palette.size() - 1)]
			var building := StaticBody3D.new()
			building.position = Vector3(cx, 0.0, cz)
			add_child(building)
			var collider := CollisionShape3D.new()
			var shape := BoxShape3D.new()
			shape.size = Vector3(width, height, depth)
			collider.shape = shape
			collider.position.y = height * 0.5
			building.add_child(collider)
			var body_mesh := BoxMesh.new()
			body_mesh.size = Vector3(width, height, depth)
			var body := MeshInstance3D.new()
			body.mesh = body_mesh
			body.position.y = height * 0.5
			var wall := StandardMaterial3D.new()
			wall.albedo_color = facade
			wall.roughness = 0.72
			wall.metallic = 0.12
			body.material_override = wall
			building.add_child(body)
			_add_box(Vector3(cx, height + 0.22, cz), Vector3(width + 1.2, 0.45, depth + 1.2), facade.darkened(0.2), 0.12, 0.65)
			_add_windows(building, width, depth, height)
			_add_rooftop(building, width, depth, height)
			if (x + z) % 3 == 0:
				_add_shopfront(building, width, depth)

func _add_windows(parent: Node3D, width: float, depth: float, height: float) -> void:
	var floors := clampi(int(height / 4.0), 2, 26)
	var across := clampi(int(width / 3.1), 4, 14)
	var along := clampi(int(depth / 3.1), 4, 14)
	var lit_material := StandardMaterial3D.new()
	lit_material.albedo_color = Color(0.95, 0.62, 0.31)
	lit_material.emission_enabled = true
	lit_material.emission = Color(0.42, 0.18, 0.055)
	lit_material.roughness = 0.22
	var dark_material := glass_material
	for side in range(4):
		var mm := MultiMesh.new()
		var pane := BoxMesh.new()
		pane.size = Vector3(1.15, 1.55, 0.075) if side < 2 else Vector3(0.075, 1.55, 1.15)
		mm.mesh = pane
		mm.transform_format = MultiMesh.TRANSFORM_3D
		var count := floors * (across if side < 2 else along)
		mm.instance_count = count
		var index := 0
		for floor_index in range(floors):
			for n in range(across if side < 2 else along):
				var px := -width * 0.42 + (float(n) / max(1, (across if side < 2 else along) - 1)) * width * 0.84
				var py := 2.0 + floor_index * ((height - 3.0) / floors)
				var local_pos: Vector3
				if side == 0:
					local_pos = Vector3(px, py, -depth * 0.501)
				elif side == 1:
					local_pos = Vector3(px, py, depth * 0.501)
				elif side == 2:
					local_pos = Vector3(-width * 0.501, py, px)
				else:
					local_pos = Vector3(width * 0.501, py, px)
				mm.set_instance_transform(index, Transform3D(Basis(), local_pos))
				index += 1
		var windows := MultiMeshInstance3D.new()
		windows.multimesh = mm
		windows.material_override = dark_material
		parent.add_child(windows)
		# Warm emissive accents on selected window bands.
		if rng.randf() < 0.3:
			windows.material_override = lit_material

func _add_rooftop(parent: Node3D, width: float, depth: float, height: float) -> void:
	for i in range(3):
		var unit := MeshInstance3D.new()
		var mesh := BoxMesh.new()
		mesh.size = Vector3(2.4, 1.1, 2.0)
		unit.mesh = mesh
		unit.position = Vector3(-width * 0.3 + i * width * 0.3, height + 0.85, 0)
		var mat := StandardMaterial3D.new()
		mat.albedo_color = Color(0.17, 0.2, 0.22)
		mat.metallic = 0.35
		unit.material_override = mat
		parent.add_child(unit)
	var tank := MeshInstance3D.new()
	var cylinder := CylinderMesh.new()
	cylinder.top_radius = 1.15
	cylinder.bottom_radius = 1.15
	cylinder.height = 2.8
	tank.mesh = cylinder
	tank.position = Vector3(width * 0.25, height + 1.8, depth * 0.22)
	var tank_mat := StandardMaterial3D.new()
	tank_mat.albedo_color = Color(0.27, 0.31, 0.32)
	tank_mat.metallic = 0.52
	tank_mat.roughness = 0.42
	tank.material_override = tank_mat
	parent.add_child(tank)

func _add_shopfront(parent: Node3D, width: float, depth: float) -> void:
	var storefront := MeshInstance3D.new()
	var pane := BoxMesh.new()
	pane.size = Vector3(width * 0.72, 2.6, 0.09)
	storefront.mesh = pane
	storefront.position = Vector3(0, 1.7, -depth * 0.505)
	var glass := StandardMaterial3D.new()
	glass.albedo_color = Color(0.025, 0.16, 0.18)
	glass.metallic = 0.48
	glass.roughness = 0.16
	storefront.material_override = glass
	parent.add_child(storefront)
	var awning := MeshInstance3D.new()
	var awning_mesh := BoxMesh.new()
	awning_mesh.size = Vector3(width * 0.82, 0.35, 1.35)
	awning.mesh = awning_mesh
	awning.position = Vector3(0, 3.45, -depth * 0.52)
	var awning_mat := StandardMaterial3D.new()
	awning_mat.albedo_color = Color(0.74, rng.randf_range(0.19, 0.42), 0.11)
	awning.material_override = awning_mat
	parent.add_child(awning)

func _make_street_furniture() -> void:
	for i in range(GRID + 1):
		var p := (float(i) - GRID * 0.5) * BLOCK_SPACING
		for j in range(GRID):
			var along := (float(j) - (GRID - 1) * 0.5) * BLOCK_SPACING
			for side in [-1.0, 1.0]:
				var lamp_x := p + side * (ROAD_WIDTH * 0.5 + 2.2)
				_add_cylinder(Vector3(lamp_x, 4.0, along), 0.12, 8.0, Color(0.15, 0.17, 0.18))
				_add_box(Vector3(lamp_x + side * 1.2, 7.7, along), Vector3(2.4, 0.12, 0.16), Color(0.16, 0.18, 0.19), 0.35, 0.45)
				_add_box(Vector3(lamp_x + side * 2.1, 7.58, along), Vector3(0.55, 0.18, 0.34), Color(1.0, 0.72, 0.38), 0.0, 0.25)
	for i in range(22):
		var x := rng.randf_range(-235.0, 235.0)
		var z := rng.randf_range(-235.0, 235.0)
		_add_cylinder(Vector3(x, 2.5, z), 0.28, 5.0, Color(0.31, 0.19, 0.1))
		for frond in range(6):
			var leaf := MeshInstance3D.new()
			var leaf_mesh := SphereMesh.new()
			leaf_mesh.radius = 1.65
			leaf_mesh.height = 0.38
			leaf.mesh = leaf_mesh
			leaf.position = Vector3(x + cos(frond * TAU / 6.0) * 1.15, 5.1, z + sin(frond * TAU / 6.0) * 1.15)
			leaf.scale = Vector3(1.0, 0.42, 0.38)
			var leaf_mat := StandardMaterial3D.new()
			leaf_mat.albedo_color = Color(0.12, 0.31, 0.16)
			leaf_mat.roughness = 0.9
			leaf.material_override = leaf_mat
			add_child(leaf)

func _make_ocean() -> void:
	var ocean := MeshInstance3D.new()
	var plane := PlaneMesh.new()
	plane.size = Vector2(1600, 1600)
	ocean.mesh = plane
	ocean.position = Vector3(0, -1.35, -970)
	var material := ShaderMaterial.new()
	material.shader = load("res://shaders/water.gdshader")
	ocean.material_override = material
	add_child(ocean)

func _add_road(pos: Vector3, size: Vector3) -> void:
	var mesh := BoxMesh.new()
	mesh.size = size
	var instance := MeshInstance3D.new()
	instance.mesh = mesh
	instance.position = pos
	instance.material_override = asphalt_material
	add_child(instance)

func _add_box(pos: Vector3, size: Vector3, color: Color, metallic: float, roughness: float) -> void:
	var mesh := BoxMesh.new()
	mesh.size = size
	var instance := MeshInstance3D.new()
	instance.mesh = mesh
	instance.position = pos
	var material := StandardMaterial3D.new()
	material.albedo_color = color
	material.metallic = metallic
	material.roughness = roughness
	instance.material_override = material
	add_child(instance)

func _add_cylinder(pos: Vector3, radius: float, height: float, color: Color) -> void:
	var mesh := CylinderMesh.new()
	mesh.top_radius = radius
	mesh.bottom_radius = radius
	mesh.height = height
	var instance := MeshInstance3D.new()
	instance.mesh = mesh
	instance.position = pos
	var material := StandardMaterial3D.new()
	material.albedo_color = color
	material.roughness = 0.78
	instance.material_override = material
	add_child(instance)
