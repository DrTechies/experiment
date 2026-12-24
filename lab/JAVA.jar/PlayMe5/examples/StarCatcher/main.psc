x = 150
y = 90
score = 0
best = num(saved("best"))
sx = 60
sy = 50

def update():
    global x, y, score, best, sx, sy
    x = max(0, min(308, x + (down("right") - down("left")) * 4))
    y = max(0, min(168, y + (down("down") - down("up")) * 4))
    if abs(x - sx) < 12 and abs(y - sy) < 12:
        score += 1
        if score > best:
            best = score
            save("best", best)
        sx = rand(10, 300)
        sy = rand(20, 160)

def draw():
    shader("sky")
    rect(sx, sy, 8, 8, 16769126)
    rect(x, y, 12, 12, 16777215)
    text("Stars: " + str(score) + "   Best: " + str(best), 6, 6)
