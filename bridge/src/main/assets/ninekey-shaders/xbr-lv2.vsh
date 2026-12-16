/*
   Hyllian's xBR-lv2 Shader (vertex part), ported to the emulator core's
   OpenGL ES 2.0 inputs for NineKey. Original: libretro glsl-shaders, xbr/shaders/xbr-lv2.glsl

   Copyright (C) 2011-2016 Hyllian - sergiogdb@gmail.com

   Permission is hereby granted, free of charge, to any person obtaining a copy
   of this software and associated documentation files (the "Software"), to deal
   in the Software without restriction, including without limitation the rights
   to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
   copies of the Software, and to permit persons to whom the Software is
   furnished to do so, subject to the following conditions:

   The above copyright notice and this permission notice shall be included in
   all copies or substantial portions of the Software.

   THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
   IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
   FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
   AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
   LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
   OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
   THE SOFTWARE.

   Incorporates some of the ideas from SABR shader. Thanks to Joshua Street.
*/
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif

attribute vec4 a_position;
attribute vec2 a_texcoord0;
// 1 / texture size, set by the core.
uniform vec2 u_texelDelta;

varying vec2 texCoord;
varying vec4 t1;
varying vec4 t2;
varying vec4 t3;
varying vec4 t4;
varying vec4 t5;
varying vec4 t6;
varying vec4 t7;

void main() {
    gl_Position = a_position;
    float dx = u_texelDelta.x;
    float dy = u_texelDelta.y;
    texCoord = a_texcoord0;
    texCoord.x *= 1.00000001;
    t1 = a_texcoord0.xxxy + vec4(-dx, 0.0, dx, -2.0 * dy); // A1 B1 C1
    t2 = a_texcoord0.xxxy + vec4(-dx, 0.0, dx,       -dy); //  A  B  C
    t3 = a_texcoord0.xxxy + vec4(-dx, 0.0, dx,       0.0); //  D  E  F
    t4 = a_texcoord0.xxxy + vec4(-dx, 0.0, dx,        dy); //  G  H  I
    t5 = a_texcoord0.xxxy + vec4(-dx, 0.0, dx,  2.0 * dy); // G5 H5 I5
    t6 = a_texcoord0.xyyy + vec4(-2.0 * dx, -dy, 0.0, dy); // A0 D0 G0
    t7 = a_texcoord0.xyyy + vec4( 2.0 * dx, -dy, 0.0, dy); // C4 F4 I4
}
