#version 150
uniform sampler2D Sampler0;
in vec2 uv; in float heat; in float facing; in float sun;
out vec4 fragColor;
void main() { vec4 t = texture(Sampler0, uv); if (t.a < 0.1 || heat + sun < 0.04) discard; float l = dot(t.rgb, vec3(0.3, 0.59, 0.11)); fragColor = vec4(heat * (0.62 + 0.26 * facing + 0.12 * l), sun, 0.0, 1.0); }
