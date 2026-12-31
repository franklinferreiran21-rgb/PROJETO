# Architecture

## Application layers

- **ui/** — Android activities and presentation-level wiring.
- **game/** — game lifecycle and the OpenGL surface.
- **game/render/** — rendering pipeline, shaders, camera and scene drawing.
- **game/world/** — planned world, terrain, environment and entity systems.
- **input/** — touch input and virtual controls.
- **assets/** — runtime models, textures, audio and level data.
- **test/** — automated tests.

## Current implementation

The project currently contains a Java Android entry point, an OpenGL ES 2.0 surface, a basic world renderer and a virtual movement joystick. The renderer still draws a simple ground plane; this is a foundation, not a finished open-world game.

## Conventions

- Keep Android UI code out of the renderer.
- Keep world simulation separate from drawing.
- Put touch and controller handling in the input package.
- Prefer small classes with a single responsibility.
- Optimize textures, geometry and draw calls for mobile hardware.
