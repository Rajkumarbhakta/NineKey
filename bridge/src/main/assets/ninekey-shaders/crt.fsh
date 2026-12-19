/*
   NineKey: CRT screen look. Each row of game pixels becomes a bright scanline with dark gaps,
   and neighbouring pixels in a row blend a little, like a tube screen.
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

vec3 pixelAt(float column, float row) {
    return texture2D(sampler0, vec2(column + 0.5, row + 0.5) * u_texelDelta).rgb;
}

void main() {
    float scale = max(u_setting.x, 1.0);
    vec2 cell = texCoord / u_texelDelta;
    float row = floor(cell.y);

    // Blend sideways between the two nearest pixels, keeping most of the sharpness.
    float x = cell.x - 0.5;
    float left = floor(x);
    vec3 colour = mix(pixelAt(left, row), pixelAt(left + 1.0, row), smoothstep(0.0, 1.0, fract(x)));

    // The beam is brightest in the middle of the row and wider for bright colours.
    float across = fract(cell.y) - 0.5;
    float brightness = dot(colour, vec3(0.299, 0.587, 0.114));
    float spread = 0.3 + 0.15 * brightness;
    float beam = exp(-across * across / (2.0 * spread * spread));

    // Scanlines need a few screen pixels per row to look right; fade them out when smaller.
    float strength = smoothstep(1.0, 3.0, scale);
    float light = mix(1.0, beam * 1.35, strength);

    gl_FragColor = vec4(colour * light, 1.0);
}
