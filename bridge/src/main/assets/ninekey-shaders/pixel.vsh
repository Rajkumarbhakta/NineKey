/*
   NineKey: vertex shader for the LCD and CRT screen looks (lcd.fsh, crt.fsh).
   It only passes the picture's position on; the looks are made in the fragment shaders.
*/
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif

attribute vec4 a_position;
attribute vec2 a_texcoord0;

varying vec2 texCoord;

void main() {
    gl_Position = a_position;
    texCoord = a_texcoord0;
}
