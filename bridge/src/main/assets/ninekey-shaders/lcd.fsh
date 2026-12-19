/*
   NineKey: LCD screen look. Every game pixel gets a thin dark border, like the grid of a small
   handset display, and the picture is lifted a little to make up for the lines.
   Inputs follow the core's shader contract: sampler0, u_texelDelta (1 / texture size) and
   u_setting.x = how big one game pixel is on screen (set by NineKey).
*/
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif

uniform sampler2D sampler0;
uniform vec2 u_texelDelta;
uniform vec4 u_setting;

varying vec2 texCoord;

void main() {
    float scale = max(u_setting.x, 1.0);
    vec2 cell = texCoord / u_texelDelta;
    vec2 inside = fract(cell);
    // The colour of the whole game pixel, read from its middle.
    vec3 colour = texture2D(sampler0, (floor(cell) + 0.5) * u_texelDelta).rgb;

    // Each line is about one screen pixel wide (half of it on each side of a border), counted in game
    // pixels; the lines fade out when the pixels are too small for them.
    float width = clamp(0.7 / scale, 0.04, 0.22);
    float strength = 0.1 + 0.3 * smoothstep(1.0, 3.0, scale);
    vec2 edge = min(inside, 1.0 - inside);
    vec2 line = 1.0 - smoothstep(vec2(0.0), vec2(width), edge);
    float dark = max(line.x, line.y);

    gl_FragColor = vec4(colour * (1.0 - strength * dark) * (1.0 + 0.1 * strength), 1.0);
}
