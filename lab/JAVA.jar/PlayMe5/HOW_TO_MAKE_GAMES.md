# Making PlayMe5 games

Use Python 3.10+ and install Pillow for custom artwork:

\`\`\`powershell
py -m pip install pillow
\`\`\`

Create a folder with \`main.psc\`, optional \`settings.ini\`, optional \`shaders/*.psl2\`,
and optional \`icon.*\` / \`thumbnail.*\` art. Then compile it:

\`\`\`powershell
py tools/make_psp.py examples/StarCatcher
\`\`\`

The compiler emits a \`.psp\` package. It contains \`settings.ini\`, a nested \`.g\`
archive, and optional cover files. The \`.g\` archive contains compiled \`game.pso\`
bytecode and optional compiled shader bytecode under \`shaders/*.pso\`; it does not
contain editable source files.

Copy the resulting \`.psp\` into:

\`\`\`
.minecraft/PlayStation5/Games/
\`\`\`

## PSC and PSL2 language

PSC is a deliberately small Python-like language. It supports numbers, strings,
variables, \`def\`, \`if\`, \`while\`, \`break\`, \`return\`, \`and\`, \`or\`, and \`not\`.
It does not support imports, arbitrary Python execution, lists, classes, filesystem
access, sockets, or native code. The runtime executes PSO1 bytecode through a
limited VM and a small fixed host-call table.

Screen size is 320x180 at 20 frames per second. Define \`update()\` and \`draw()\`.
Available calls:

- \`rect(x, y, width, height, rgb)\`
- \`text(value, x, y[, rgb])\`
- \`shader(name)\`
- \`down(key)\`
- \`save(key, value)\`, \`saved(key)\`
- \`rand(a, b)\`, \`sin(x)\`, \`cos(x)\`, \`abs(x)\`, \`min(a,b)\`, \`max(a,b)\`, \`floor(x)\`, \`str(x)\`, \`num(value)\`

A shader source file defines \`shade(x, y, t)\` for an 80x45 grid.

## Artwork

\`icon.psgi\` supports 128x128. \`icon.png\` must be 64x64. ICO and JPG icons
are 32x32. Thumbnails can use THU, PSNG, PNG, JPEG, or WebP and can be up to
1028 pixels per side.

Make the custom formats with:

\`\`\`powershell
py tools/make_art.py cover.png icon.psgi
py tools/make_art.py cover.png thumbnail.thu
\`\`\`

## Package pricing

Put a \`.cost/play.price\` file in the game folder. Use \`Free: Free\`, \`Free: 0\`,
\`0\`, \`Payed: 5\`, or a numeric amount. This prototype Store installs free
packages only; the game runtime does not process payments.
