#version 150
in vec3 Position; in vec4 Color; in vec2 UV0; in ivec2 UV1; in ivec2 UV2; in vec3 Normal;
uniform mat4 ModelViewMat; uniform mat4 ProjMat;
out vec2 uv; out float heat; out float facing; out float sun;
void main() { gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0); uv = UV0; heat = Color.r; sun = Color.g; vec3 n = mat3(ModelViewMat) * Normal; facing = length(n) > 0.01 ? abs(normalize(n).z) : 0.7; }
